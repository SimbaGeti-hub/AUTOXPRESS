package com.autoxpress.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autoxpress.entity.Role;
import com.autoxpress.entity.User;
import com.autoxpress.security.AppUserDetails;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Checks who may open which page. */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityRulesTest {

    @Autowired
    private MockMvc mvc;

    private static UserDetails principal(String role) {
        Role r = new Role();
        r.setName(role);
        User u = new User();
        u.setUsername(role.toLowerCase());
        u.setFullName("Test " + role);
        u.setPasswordHash("x");
        u.setRole(r);
        u.setMustChangePassword(false);
        ReflectionTestUtils.setField(u, "id", 1L);
        return new AppUserDetails(u);
    }

    @Test
    void anonymousVisitorIsSentToTheLoginPage() throws Exception {
        mvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void loginPageIsPublic() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void landingPageIsPublic() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    void cashierCannotOpenManagerAndAdminPages() throws Exception {
        for (String path : List.of("/dashboard", "/products", "/batches", "/suppliers", "/reports", "/admin/users")) {
            mvc.perform(get(path).with(user(principal("CASHIER")))).andExpect(status().isForbidden());
        }
    }

    @Test
    void mechanicCannotOpenSalesOrCustomers() throws Exception {
        for (String path : List.of("/sales", "/customers", "/debtors")) {
            mvc.perform(get(path).with(user(principal("MECHANIC")))).andExpect(status().isForbidden());
        }
    }

    @Test
    void mechanicCanOpenTheTireClinic() throws Exception {
        mvc.perform(get("/clinic").with(user(principal("MECHANIC")))).andExpect(status().isOk());
    }

    @Test
    void managerCannotOpenAdminPages() throws Exception {
        for (String path : List.of("/admin/audit", "/admin/users")) {
            mvc.perform(get(path).with(user(principal("MANAGER")))).andExpect(status().isForbidden());
        }
    }

    @Test
    void managerCanOpenTheDashboard() throws Exception {
        mvc.perform(get("/dashboard").with(user(principal("MANAGER")))).andExpect(status().isOk());
    }

    @Test
    void formPostWithoutTheCsrfTokenIsRejected() throws Exception {
        MvcResult result = mvc.perform(post("/suppliers").with(user(principal("MANAGER")))).andReturn();
        int status = result.getResponse().getStatus();
        String location = result.getResponse().getRedirectedUrl();
        // refused either with 403 or by a redirect to the login page, never accepted
        boolean refused = status == 403 || (status == 302 && location != null && location.contains("/login"));
        assertThat(refused).as("status %s, redirect %s", status, location).isTrue();
    }

    @Test
    void formPostWithTheCsrfTokenIsAccepted() throws Exception {
        // an empty supplier form passes the CSRF check and is then shown again with validation messages
        mvc.perform(post("/suppliers").with(user(principal("MANAGER"))).with(csrf())).andExpect(status().isOk());
    }
}
