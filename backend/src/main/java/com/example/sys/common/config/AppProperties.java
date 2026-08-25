package com.example.sys.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 应用自定义配置，绑定 application.yml 中的 app.* 。
 */
@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Security security = new Security();
    private Jwt jwt = new Jwt();
    private Ai ai = new Ai();

    @Data
    public static class Security {
        /** 首次启动是否初始化种子账号占位密码。 */
        private boolean initSeedPassword = true;
        private String defaultAdminPassword = "admin123";
        private String defaultUserPassword = "user123";
        /** 是否开启登录图形验证码（关闭便于接口调试）。 */
        private boolean captchaEnabled = true;
    }

    @Data
    public static class Jwt {
        private String secret;
        private long expireMinutes = 720;
        private String header = "Authorization";
        private String prefix = "Bearer ";
    }

    @Data
    public static class Ai {
        private int rateLimitPerMinute = 20;
        private int maxToolRounds = 5;
        private int requestTimeoutSeconds = 60;
    }
}
