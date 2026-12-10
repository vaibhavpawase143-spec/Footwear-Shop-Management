package com.footwear.saas.modules.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class ClientIpResolver {

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
    );

    private final Set<String> trustedProxies;

    public ClientIpResolver(
            @Value("${app.security.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1}") String trustedProxiesStr
    ) {
        this.trustedProxies = Arrays.stream(trustedProxiesStr.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    public String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }

        String remoteAddr = request.getRemoteAddr();

        // Only trust X-Forwarded-For if request came from a designated trusted proxy or loopback
        if (remoteAddr != null && (trustedProxies.contains(remoteAddr) || isLoopback(remoteAddr))) {
            String xForwardedFor = request.getHeader("X-Forwarded-For");
            if (StringUtils.hasText(xForwardedFor)) {
                // First IP in list is client's original IP
                String clientIp = xForwardedFor.split(",")[0].trim();
                if (isValidIp(clientIp)) {
                    return clientIp;
                }
            }
        }

        return remoteAddr != null ? remoteAddr : "unknown";
    }

    private boolean isLoopback(String ip) {
        return "127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip);
    }

    private boolean isValidIp(String ip) {
        return StringUtils.hasText(ip) && (IPV4_PATTERN.matcher(ip).matches() || ip.contains(":"));
    }
}

