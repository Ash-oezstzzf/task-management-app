package dev.portfolio.tasks.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the Angular app for its client-side routes, so a refresh or a deep link to /board works.
 * The routes are listed explicitly: unknown paths still return 404 instead of the app shell.
 */
@Controller
public class SpaRoutesController {

    @GetMapping({"/login", "/board", "/activity"})
    public String app() {
        return "forward:/index.html";
    }
}
