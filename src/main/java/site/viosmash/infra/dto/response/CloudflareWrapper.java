package site.viosmash.infra.dto.response;

import lombok.Data;

public class CloudflareWrapper {

    @Data
    public static class ResponseList {

        private Boolean success;

        private java.util.List<CloudflareResponse> result;
    }

    @Data
    public static class ResponseSingle {

        private Boolean success;

        private CloudflareResponse result;
    }
}
