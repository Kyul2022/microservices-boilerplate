package com.example.user_service;

import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestTemplate;
import org.springframework.beans.factory.annotation.Value;

import com.example.user_service.LoginResponse.UserInfo;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.http.*;


@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;
    
    private final RestTemplate restTemplate;
    
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    
    @JsonProperty("user_info")
    private UserInfo userInfo;
    
    public UserService() {
        this.restTemplate = new RestTemplate();
    }
    
    @Autowired
    private KeycloakService keycloakService;
    
    @Value("${keycloak.token-uri}")
    private String tokenUri;
    
    @Value("${keycloak.client-id}")
    private String clientId;
    
    @Value("${keycloak.client-secret}")
    private String clientSecret;

    @Transactional
    public User registerUser(UserRegistrationRequest request) {
        // Check if user already exists
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new RuntimeException("User with email " + request.getEmail() + " already exists");
        }

        // Create user in Keycloak
        String keycloakId = keycloakService.createUser(
            request.getEmail(),
            request.getPassword(),
            request.getFirstName(),
            request.getLastName()
        );

        // Save user in local database
        User user = new User(keycloakId, request.getEmail(), request.getFirstName(), request.getLastName());
        return userRepository.save(user);
    }
    
    public LoginResponse loginUser(LoginRequest request) {
        // Verify user exists in our database
        Optional<User> userOpt = userRepository.findByEmail(request.getEmail());
        System.out.println("test : "+userRepository.findAll().toString());
        if (userOpt.isEmpty()) {
            throw new RuntimeException("User not found");
        }
        
        User user = userOpt.get();
        
        // Authenticate with Keycloak
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "password");
        body.add("client_id", clientId);
        body.add("client_secret", clientSecret);
        body.add("username", request.getEmail());
        body.add("password", request.getPassword());
        
        HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(body, headers);
        
        try {
        	  Map<String, Object> tokenResponse = authenticateWithKeycloak(request);
            
              // Create user info
              LoginResponse.UserInfo userInfo = new LoginResponse.UserInfo(
                  user.getEmail(),
                  user.getFirstName(),
                  user.getLastName(),
                  user.getKeycloakId()
              );
        	  
            LoginResponse response2 = new LoginResponse(
                    (String) tokenResponse.get("access_token"),
                    (String) tokenResponse.get("refresh_token"),
                    (String) tokenResponse.getOrDefault("token_type", "Bearer"),
                    (Integer) tokenResponse.getOrDefault("expires_in", 3600),
                    userInfo
                );
            
            logger.info("Login successful for user: {}", request.getEmail());
            return response2;
            
        } catch (Exception e) {
            throw new RuntimeException("Invalid credentials");
        }
    }
    
    private Map<String, Object> authenticateWithKeycloak(LoginRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "password");
        body.add("client_id", clientId);
        body.add("client_secret", clientSecret);
        body.add("username", request.getEmail());
        body.add("password", request.getPassword());
        
        HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(body, headers);
        
        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(tokenUri, entity, Map.class);
            
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                return response.getBody();
            } else {
                throw new RuntimeException("Authentication failed with Keycloak");
            }
            
        } catch (RestClientException e) {
            logger.error("Keycloak authentication failed for user: {}", request.getEmail(), e);
            throw new RuntimeException("Authentication failed: " + e.getMessage());
        }
    }
}