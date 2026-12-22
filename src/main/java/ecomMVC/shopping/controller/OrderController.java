package ecomMVC.shopping.controller;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttributes;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ecomMVC.shopping.constant.Constant;
import ecomMVC.shopping.dto.CheckoutResult;
import ecomMVC.shopping.service.CartService;
import ecomMVC.shopping.service.OrderService;
import ecomMVC.shopping.service.ProductService;
import jakarta.servlet.http.HttpSession;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;

@Controller
// Khai báo: Bất cứ biến nào có tên này được đưa vào Model, hãy tự động ném nó
// vào Session
@SessionAttributes({ "selectedItems", "totalOrderPrice" })
@FieldDefaults(level = AccessLevel.PRIVATE)
public class OrderController {

    @Autowired
    ProductService productService;

    @Autowired
    CartService cartService;

    @Autowired
    OrderService orderService;

    @GetMapping("/order/summary")
    public String showOrders(Model model) {

        if (model.containsAttribute("orderItems")) {

            @SuppressWarnings("unchecked")
            Map<String, Integer> orderItems = (Map<String, Integer>) model.getAttribute("orderItems");

            CheckoutResult result = productService.processCheckout(orderItems);

            if (result.hasErrors()) {
                model.addAttribute("errorList", result.getErrorMessages());
                // return "redirect:/products";
            }

            model.addAttribute("selectedItems", result.getSelectedItems());
            model.addAttribute("totalOrderPrice", result.getTotalOrderPrice());
        }

        if (!model.containsAttribute("selectedItems")) {
            return "redirect:/products";
        }

        model.addAttribute("currentUrl", "/order/summary");
        model.addAttribute("previous", "Trang sản phẩm");
        model.addAttribute("backUrl", "/products");

        return Constant.ORDERS;
    }

    @PostMapping("/order/checkout")
    public String processCheckout(
            // @ModelAttribute OrderRequest orderRequest,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        Map<String, Integer> orderItems = cartService.getCart(session);

        // 1. Chốt chặn cơ bản nhất
        // if (productIds == null || quantities == null || productIds.isEmpty()) {
        // redirectAttributes.addFlashAttribute("errorMessage", "Vui lòng chọn ít nhất 1
        // sản phẩm!");
        // return "redirect:/products";
        // }
        if (orderItems == null || orderItems.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Vui lòng chọn ít nhất 1 sản phẩm!");
            return "redirect:/products";
        }
        // 2. Giao toàn bộ việc nặng nhọc cho Service
        CheckoutResult result = productService.processCheckout(orderItems);

        // 3. Phân luồng điều hướng dựa trên kết quả
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorList", result.getErrorMessages());
            return "redirect:/products";
        }

        // 4. Nếu thành công, nhét vào Session (Model) và đi tiếp
        model.addAttribute("selectedItems", result.getSelectedItems());
        model.addAttribute("totalOrderPrice", result.getTotalOrderPrice());

        return "redirect:/order/summary";
    }

    // Khi chuyển trang 1 2 3 thì số lượng nhập của sản phẩm của trang trước sẽ bị
    // mất, nên cần phải lưu lại số lượng nhập của sản phẩm vào Session (Model) để
    // khi chuyển trang thì vẫn giữ nguyên số lượng nhập của sản phẩm

    // BƯỚC 3: Xử lý khi bấm "Xác nhận đặt hàng" ở trang order.html
    @PostMapping("/order/confirm")
    public String confirmOrder(
            @RequestParam("customerName") String customerName,
            @RequestParam("orderDeliveryAddress") String orderDeliveryAddress,
            @RequestParam("orderDeliveryDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate orderDeliveryDate,
            @RequestParam("productIds") List<String> productIds,
            @RequestParam("quantities") List<Integer> quantities,
            RedirectAttributes redirectAttributes) {

        // 1. Kiểm tra cấu trúc dữ liệu
        if (productIds == null || quantities == null
                || productIds.isEmpty()
                || productIds.size() != quantities.size()) {

            redirectAttributes.addFlashAttribute(
                    "errorList",
                    List.of("Dữ liệu sản phẩm không hợp lệ."));

            return "redirect:/order/summary";
        }

        // 2. Chuyển List thành Map
        Map<String, Integer> orderItems = new LinkedHashMap<>();

        for (int i = 0; i < productIds.size(); i++) {

            String productId = productIds.get(i);
            Integer quantity = quantities.get(i);

            if (productId == null || productId.isBlank()
                    || quantity == null || quantity <= 0) {

                redirectAttributes.addFlashAttribute(
                        "errorList",
                        List.of("Mã sản phẩm hoặc số lượng không hợp lệ."));

                return "redirect:/order/summary";
            }

            // Không cho phép trùng productId trong form
            if (orderItems.containsKey(productId)) {
                redirectAttributes.addFlashAttribute(
                        "errorList",
                        List.of("Danh sách sản phẩm có mã bị trùng."));

                return "redirect:/order/summary";
            }

            orderItems.put(productId, quantity);
        }

        // 3. Gọi Service xử lý toàn bộ nghiệp vụ
        CheckoutResult result = orderService.createOrder(
                customerName,
                orderDeliveryAddress,
                orderDeliveryDate,
                orderItems);

        // 4. Xử lý lỗi từ Service
        if (result.hasErrors()) {

            redirectAttributes.addFlashAttribute(
                    "errorList",
                    result.getErrorMessages());

            // Giữ lại số lượng người dùng vừa chỉnh sửa
            redirectAttributes.addFlashAttribute(
                    "orderItems",
                    orderItems);

            return "redirect:/order/summary";
        }

        // 5. Thành công
        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Đặt hàng thành công!");

        return "redirect:/products";
    }
}
