package ecomMVC.shopping.service;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.stereotype.Service;

import ecomMVC.shopping.dto.CheckoutResult;

@Service
public interface OrderService {
    public CheckoutResult createOrder(String customerName, String orderDeliveryAddress, LocalDate orderDeliveryDate, Map<String, Integer> productQuantities);
}
