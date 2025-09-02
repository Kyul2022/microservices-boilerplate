package com.example.product_service.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.product_service.dto.ProductRequest;
import com.example.product_service.dto.ProductResponse;
import com.example.product_service.model.Product;
import com.example.product_service.repository.ProductRepository;

@Service
public class ProductService {

	@Autowired
	private ProductRepository productRepo;
	
	public void createProduct(ProductRequest product) {
		Product P = Product.builder()
				.name(product.getName())
				.description(product.getDescription())
				.price(product.getPrice())
				.id(LocalDateTime.now().toString())
				.build();
		
		productRepo.save(P);
	}
	
	public List<ProductResponse> getAllProducts(){
		List<Product> products = productRepo.findAll();
		return products.stream().map(product -> mapToProductResponse(product)).toList();
	}
	
	private ProductResponse mapToProductResponse(Product P) {
		return ProductResponse.builder()
				.id(P.getId())
				.name(P.getName())
				.description(P.getDescription())
				.price(P.getPrice())
				.build();

	}
}
