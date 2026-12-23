
package ecomMVC.shopping.service.Impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ecomMVC.shopping.dto.CheckoutResult;
import ecomMVC.shopping.entity.OrderStatusEnum;
import ecomMVC.shopping.entity.ProductEntity;
import ecomMVC.shopping.entity.ProductOrderEntity;
import ecomMVC.shopping.repository.OrderRepository;
import ecomMVC.shopping.repository.ProductRepository;
import ecomMVC.shopping.service.OrderService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OrderServiceImpl implements OrderService {

    ProductRepository productRepository;
    OrderRepository orderRepository;

    @Override
    @Transactional
    public CheckoutResult createOrder(
            String customerName,
            String orderDeliveryAddress,
            LocalDate orderDeliveryDate,
            Map<String, Integer> productQuantities) {

        CheckoutResult result = new CheckoutResult();

        // 1. Validate customer information
        if (customerName == null || customerName.isBlank()) {
            result.addError("Tên khách hàng không được để trống.");
        }

        if (orderDeliveryAddress == null
                || orderDeliveryAddress.isBlank()) {
            result.addError("Địa chỉ giao hàng không được để trống.");
        }

        if (orderDeliveryDate == null
                || orderDeliveryDate.isBefore(LocalDate.now())) {
            result.addError("Ngày giao hàng không hợp lệ.");
        }

        if (productQuantities == null || productQuantities.isEmpty()) {
            result.addError("Vui lòng chọn ít nhất một sản phẩm.");
        }

        if (result.hasErrors()) {
            return result;
        }

        // 2. Sort ProductIds to reduce deadlock risk
        List<String> sortedProductIds = productQuantities.keySet()
                .stream()
                .sorted()
                .toList();

        Map<String, ProductEntity> products = new HashMap<>();

        // 3. Fetch products with PESSIMISTIC_WRITE lock
        for (String productId : sortedProductIds) {

            if (productId == null || productId.isBlank()) {
                result.addError("Mã sản phẩm không hợp lệ.");
                continue;
            }

            ProductEntity product = productRepository
                    .findByIdForUpdate(productId)
                    .orElse(null);

            if (product == null) {
                result.addError(
                    "Sản phẩm mã " + productId + " không tồn tại."
                );
                continue;
            }

            products.put(productId, product);
        }

        // 4. Validate quantity and stock
        for (String productId : sortedProductIds) {

            ProductEntity product = products.get(productId);
            Integer quantity = productQuantities.get(productId);

            if (product == null) {
                continue;
            }

            if (quantity == null || quantity <= 0) {
                result.addError(
                    "Sản phẩm mã " + productId
                    + " có số lượng không hợp lệ."
                );
                continue;
            }

            if (quantity > product.getProductAmount()) {
                result.addError(
                    "Sản phẩm '" + product.getProductName()
                    + "' vượt quá tồn kho (chỉ còn "
                    + product.getProductAmount() + ")."
                );
            }
        }

        // 5. Stop if there are errors
        if (result.hasErrors()) {
            return result;
        }

        // 6. Create ProductOrderEntity records
        List<ProductOrderEntity> orders = new ArrayList<>();

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String createUser = authentication.getName();

        for (String productId : sortedProductIds) {

            ProductEntity product = products.get(productId);
            Integer quantity = productQuantities.get(productId);

            Long unitPrice = product.getPrice();
            Long totalPrice = unitPrice * quantity;

            ProductOrderEntity order = ProductOrderEntity.builder()
                    .customerName(customerName)
                    .product(product)
                    .orderProductAmount(quantity)
                    .unitPrice(unitPrice)
                    .totalPrice(totalPrice)
                    .orderStatus(OrderStatusEnum.PENDING)
                    .orderDeliveryAddress(orderDeliveryAddress)
                    .orderDeliveryDate(orderDeliveryDate)
                    .createUser(createUser)
                    .build();

            orders.add(order);

            // Deduct stock
            product.setProductAmount(
                product.getProductAmount() - quantity
            );
        }

        // 7. Save orders
        orderRepository.saveAll(orders);

        return result;
    }
}
