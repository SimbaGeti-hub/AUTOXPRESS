package com.autoxpress.controller;

import com.autoxpress.security.AppUserDetails;
import com.autoxpress.security.Landing;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(@AuthenticationPrincipal AppUserDetails user) {
        return "redirect:" + Landing.pathFor(user.getRoleName());
    }
}
