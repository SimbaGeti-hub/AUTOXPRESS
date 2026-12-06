package com.autoxpress.security;

import com.autoxpress.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Component;

@Component
public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserService userService;
    private final RequestCache requestCache = new HttpSessionRequestCache();

    public LoginSuccessHandler(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        AppUserDetails user = (AppUserDetails) authentication.getPrincipal();
        userService.recordSuccessfulLogin(user.getId(), request.getRemoteAddr());

        String target;
        if (user.isMustChangePassword()) {
            target = request.getContextPath() + "/change-password";
        } else {
            SavedRequest saved = requestCache.getRequest(request, response);
            if (saved != null) {
                // the user was sent to the login page from somewhere: take them back there
                target = saved.getRedirectUrl();
                requestCache.removeRequest(request, response);
            } else {
                target = request.getContextPath() + Landing.pathFor(user.getRoleName());
            }
        }
        response.sendRedirect(target);
    }
}
