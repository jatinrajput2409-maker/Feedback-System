package com.feedback.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String frontendUrl = "http://localhost:5173";
    private String publicFeedbackPath = "/feedback";
    private int qrDefaultSize = 320;

    private Cors cors = new Cors();
    private Jwt jwt = new Jwt();
    private RateLimit rateLimit = new RateLimit();
    private Bootstrap bootstrap = new Bootstrap();

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class Jwt {
        private String secret = "";
        private long accessExpiration = 900_000L;
        private long refreshExpiration = 604_800_000L;
    }

    @Getter
    @Setter
    public static class RateLimit {
        private int publicRequestsPerMinute = 30;
    }

    @Getter
    @Setter
    public static class Bootstrap {
        private String superAdminEmail = "";
        private String superAdminPassword = "";
        private String superAdminName = "Platform Super Admin";
    }
}
