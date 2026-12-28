package com.smartrecover.smartrecover.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Uploaded files are intentionally NOT mapped as unrestricted static resources.
 * They are served through FileUploadController with authentication, allowlist,
 * canonical path checks, and strict response headers (nosniff + CSP).
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
}
