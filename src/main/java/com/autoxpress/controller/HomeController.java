package com.autoxpress.controller;

import com.autoxpress.security.AppUserDetails;
import com.autoxpress.security.Landing;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The public home page for visitors. Signed in users are sent to their own start page. */
@Controller
public class HomeController {

    private final String phone;
    private final String email;
    private final String address;
    private final String hours;

    public HomeController(@Value("${app.business.phone:}") String phone,
                          @Value("${app.business.email:}") String email,
                          @Value("${app.business.address:}") String address,
                          @Value("${app.business.hours:}") String hours) {
        this.phone = phone;
        this.email = email;
        this.address = address;
        this.hours = hours;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal AppUserDetails user, Model model) {
        if (user != null) {
            return "redirect:" + Landing.pathFor(user.getRoleName());
        }
        model.addAttribute("phone", phone);
        model.addAttribute("email", email);
        model.addAttribute("address", address);
        model.addAttribute("hours", hours);
        return "landing";
    }
}
