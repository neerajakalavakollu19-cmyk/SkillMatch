package com.skillmatch;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
class PageController {
    @GetMapping("/")
    ModelAndView landing() { return new ModelAndView("landing"); }

    @GetMapping({"/login","/register","/forgot-password","/verify","/reset-password","/access-denied"})
    ModelAndView account(HttpServletRequest request) {
        return new ModelAndView("account","mode",request.getRequestURI().substring(request.getContextPath().length()+1));
    }

    @GetMapping({"/workspace","/workspace/**"})
    ModelAndView workspace() { return new ModelAndView("workspace"); }
}
