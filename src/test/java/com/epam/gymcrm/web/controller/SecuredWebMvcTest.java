package com.epam.gymcrm.web.controller;

import com.epam.gymcrm.security.JwtService;
import com.epam.gymcrm.security.SecurityConfig;
import com.epam.gymcrm.security.TokenBlacklistService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Shared slice setup so controller tests exercise the real Spring Security filter chain. */
@Import(SecurityConfig.class)
abstract class SecuredWebMvcTest {

    @Autowired
    protected MockMvc mvc;
    @MockitoBean
    protected JwtService jwtService;
    @MockitoBean
    protected TokenBlacklistService tokenBlacklistService;
    @MockitoBean
    protected UserDetailsService userDetailsService;
}
