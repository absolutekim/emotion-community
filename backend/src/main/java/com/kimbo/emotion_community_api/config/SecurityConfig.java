package com.kimbo.emotion_community_api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.http.HttpStatus;

import com.kimbo.emotion_community_api.security.AppUserDetailsService;
import com.kimbo.emotion_community_api.security.CredentialsVersionValidationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	private final AppUserDetailsService userDetailsService;
	private final CredentialsVersionValidationFilter credentialsVersionValidationFilter;

	public SecurityConfig(
			AppUserDetailsService userDetailsService,
			CredentialsVersionValidationFilter credentialsVersionValidationFilter) {
		this.userDetailsService = userDetailsService;
		this.credentialsVersionValidationFilter = credentialsVersionValidationFilter;
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(provider);
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
				.addFilterAfter(credentialsVersionValidationFilter,
						org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
				.csrf(csrf -> {
					CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
					requestHandler.setCsrfRequestAttributeName(null);
					csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
							.csrfTokenRequestHandler(requestHandler)
							.ignoringRequestMatchers("/api/emotions/**");
				})
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/api/dev/**").permitAll()
						.requestMatchers("/api/auth/csrf", "/api/auth/signup", "/api/auth/login").permitAll()
						.requestMatchers("/api/emotions/**").permitAll()
						.requestMatchers(
								"/api/auth/me",
								"/api/auth/logout",
								"/api/auth/password",
								"/api/auth/withdraw",
								"/api/auth/nickname",
								"/api/auth/today-emotion-public",
								"/api/auth/profile/**")
							.authenticated()
						.requestMatchers("/api/diaries", "/api/diaries/**").authenticated()
						.requestMatchers(HttpMethod.GET, "/api/community/posts").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/community/posts/*").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/community/posts/*/comments").permitAll()
						.requestMatchers("/api/community/me", "/api/community/me/**").authenticated()
						.requestMatchers("/api/community/notifications", "/api/community/notifications/**")
							.authenticated()
												.requestMatchers(HttpMethod.POST, "/api/community/posts/*/recommend").authenticated()
						.requestMatchers(HttpMethod.DELETE, "/api/community/posts/*/recommend").authenticated()
						.requestMatchers("/api/community/posts/images", "/api/community/posts/images/**")
							.authenticated()
						.requestMatchers(HttpMethod.POST, "/api/community/posts").authenticated()
						.requestMatchers(HttpMethod.POST, "/api/community/posts/*/comments").authenticated()
						.requestMatchers(HttpMethod.PUT, "/api/community/posts/**").authenticated()
						.requestMatchers(HttpMethod.DELETE, "/api/community/posts/**").authenticated()
						.requestMatchers(HttpMethod.PUT, "/api/community/comments/**").authenticated()
						.requestMatchers(HttpMethod.DELETE, "/api/community/comments/**").authenticated()
						.anyRequest().denyAll())
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint((request, response, authException) -> response
								.setStatus(HttpStatus.UNAUTHORIZED.value()))
						.accessDeniedHandler((request, response, accessDeniedException) -> response
								.setStatus(HttpStatus.FORBIDDEN.value())));

		return http.build();
	}
}