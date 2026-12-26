package com.telemedicine.system.controller;

import com.telemedicine.system.model.MedicineOrder;
import com.telemedicine.system.security.UserPrincipal;
import com.telemedicine.system.service.Cart;
import com.telemedicine.system.service.PharmacyService;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/patient")
@RequiredArgsConstructor
public class PharmacyController {

    private final PharmacyService pharmacyService;
    private final Cart cart;

    @GetMapping("/pharmacy")
    public String catalog(@AuthenticationPrincipal UserPrincipal user, Model model) {
        model.addAttribute("medicines", pharmacyService.findCatalog());
        model.addAttribute("prescribed", pharmacyService.findPrescribedQuantities(user.getId()));
        model.addAttribute("cartCount", cart.getCount());
        return "patient/pharmacy";
    }

    @GetMapping("/cart")
    public String cart(@AuthenticationPrincipal UserPrincipal user, Model model) {
        List<PharmacyService.CartLine> lines = pharmacyService.findCartLines(user.getId(), cart.getQuantities());
        model.addAttribute("lines", lines);
        model.addAttribute("total", lines.stream().map(PharmacyService.CartLine::sum).reduce(BigDecimal.ZERO, BigDecimal::add));
        return "patient/cart";
    }

    @PostMapping("/cart/add")
    public String add(@AuthenticationPrincipal UserPrincipal user, @RequestParam Long medicineId, RedirectAttributes flash) {
        int inCart = cart.getQuantities().getOrDefault(medicineId, 0);
        pharmacyService.requireAvailable(user.getId(), medicineId, inCart + 1);
        cart.add(medicineId);
        flash.addFlashAttribute("flashMessage", "Добавлено в корзину");
        return "redirect:/patient/pharmacy";
    }

    @PostMapping("/cart/update")
    public String update(@AuthenticationPrincipal UserPrincipal user,
                         @RequestParam Long medicineId, @RequestParam int quantity) {
        if (quantity > 0) {
            pharmacyService.requireAvailable(user.getId(), medicineId, quantity);
        }
        cart.set(medicineId, quantity);
        return "redirect:/patient/cart";
    }

    @PostMapping("/orders")
    public String placeOrder(@AuthenticationPrincipal UserPrincipal user, RedirectAttributes flash) {
        Map<Long, Integer> quantities = cart.takeAll();
        try {
            MedicineOrder order = pharmacyService.placeOrder(user.getId(), quantities);
            flash.addFlashAttribute("flashMessage", "Заказ №%d оформлен".formatted(order.getId()));
            return "redirect:/patient/orders";
        } catch (RuntimeException e) {
            cart.putBack(quantities);
            throw e;
        }
    }

    @GetMapping("/orders")
    public String orders(@AuthenticationPrincipal UserPrincipal user, @RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("orders", pharmacyService.findOrders(user.getId(), page));
        return "patient/orders";
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancel(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                         HttpServletRequest request, RedirectAttributes flash) {
        pharmacyService.cancelByPatient(user.getId(), id);
        flash.addFlashAttribute("flashMessage", "Заказ отменён");
        return PreviousPage.redirect(request, "/patient/orders");
    }
}
