package com.pleysje.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves index.html for client side routes of the React app (anything without a dot, outside /api). */
@Controller
public class SpaController {

    @GetMapping({"/", "/{path:^(?!api|actuator|assets)[^.]*}", "/{path:^(?!api|actuator|assets)[^.]*}/**"})
    public String index() {
        return "forward:/index.html";
    }
}
