package com.zhq.taskforge.framework.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.zhq.taskforge.framework.security.filter.JwtAuthenticationFilter;
import com.zhq.taskforge.framework.security.handle.AuthenticationEntryPointImpl;
import com.zhq.taskforge.framework.security.handle.LogoutSuccessHandlerImpl;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private AuthenticationEntryPointImpl authenticationEntryPoint;

    @Autowired
    private LogoutSuccessHandlerImpl logoutSuccessHandler;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {
        httpSecurity
                .csrf(csrf -> csrf.disable())
                // 允许同域 iframe（系统接口页嵌 Knife4j）；默认 DENY 会导致空白
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                // JWT 无状态：对照 pmhub；若开 session，浏览器 JSESSIONID 会和 Token 抢 SecurityContext，出现「刚 getInfo 成功、下一个接口 401」
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(authenticationEntryPoint))
                .logout(logout -> logout.logoutSuccessHandler(logoutSuccessHandler))
                .authorizeHttpRequests(auth -> auth.requestMatchers(
                        "/doc.html", "/login", "/register",
                        "/v3/api-docs/**", "/swagger-ui/**", "/webjars/**",
                        "/favicon.ico", "/captchaImage",
                        "/profile/**",
                        "/public/link/open",
                        "/oa/wx/callback",
                        "/oauth2/token",
                        "/oauth2/client",
                        "/websocket/**").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return httpSecurity.build();
    }
}
