package com.autoxpress.security;

import com.autoxpress.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private final UserService userService;

    public LoginFailureHandler(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String target;
        if (exception instanceof LockedException) {
            target = "/login?locked";
        } else if (exception instanceof DisabledException) {
            target = "/login?disabled";
        } else {
            String username = request.getParameter("username");
            userService.recordFailedLogin(username, request.getRemoteAddr());
            target = userService.isLocked(username) ? "/login?locked" : "/login?error";
        }
        response.sendRedirect(request.getContextPath() + target);
    }
}
