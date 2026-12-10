package com.footwear.saas.modules.backup.cloud;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.google.drive")
public class GoogleDriveProperties {

    private boolean enabled = false;
    private String clientId = "";
    private String clientSecret = "";
    private String refreshToken = "";
    private String folderId = "";
    private String tokenUri = "https://oauth2.googleapis.com/token";
    private String uploadUri = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart";
    private String apiUri = "https://www.googleapis.com/drive/v3/files";
}

