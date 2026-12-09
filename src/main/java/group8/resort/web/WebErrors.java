package group8.resort.web;

import group8.resort.domain.Principal;
import group8.resort.service.RuleViolation;
import jakarta.servlet.http.HttpServletResponse;
import java.util.NoSuchElementException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice
public class WebErrors {
    @ModelAttribute("viewer")
    Principal viewer(@AuthenticationPrincipal Principal principal) { return principal; }

    @ExceptionHandler(NoSuchElementException.class)
    String missing(HttpServletResponse response, Model model) {
        response.setStatus(404);
        model.addAttribute("error", "This page could not be found.");
        return "problem";
    }

    @ExceptionHandler(RuleViolation.class)
    String validation(RuleViolation error, HttpServletResponse response, Model model) {
        response.setStatus(400);
        model.addAttribute("error", error.getMessage());
        return "problem";
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    String malformed(HttpServletResponse response, Model model) {
        response.setStatus(400);
        model.addAttribute("error", "Check that all required fields have valid values.");
        return "problem";
    }
}
