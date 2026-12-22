package ecomMVC.shopping.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import ecomMVC.shopping.entity.ProductOrderEntity;

public interface OrderRepository extends JpaRepository<ProductOrderEntity, Long> {
    
}
