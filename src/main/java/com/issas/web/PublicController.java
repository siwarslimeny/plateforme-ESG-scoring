package com.issas.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Public landing page: everything about ISO 14001 and ISO 26000 and about the self-assessment method. No login needed. */
@Controller
public class PublicController {
    @GetMapping("/home")
    public String home(HttpSession session, Model m) {
        m.addAttribute("loggedIn", session.getAttribute("user") != null);
        return "home";
    }
}
