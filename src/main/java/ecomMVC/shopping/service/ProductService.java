package ecomMVC.shopping.service;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import ecomMVC.shopping.dto.CheckoutResult;
import ecomMVC.shopping.dto.req.OrderItemRequest;
import ecomMVC.shopping.dto.res.ProductResponse;

@Service
public interface ProductService {
    public List<ProductResponse> getAllProducts();

    public ProductResponse getProductById(String productId);

    public void validateProductAndQuantity(String productId,
            Integer quantity, CheckoutResult result);

    public CheckoutResult processCheckout(Map<String, Integer> cart);

    public Page<ProductResponse> getActiveProductsWithFilters(
            String productName, String productTypeId, String description, int page, int size);

}
