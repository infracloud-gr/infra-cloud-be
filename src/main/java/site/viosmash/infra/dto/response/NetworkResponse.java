package site.viosmash.infra.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NetworkResponse {

    private String id;

    private String name;

    private String code;

    private LocalDateTime createdAt;


    public NetworkResponse(String id, String name, LocalDateTime createdAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.createdAt = createdAt;
    }

    public NetworkResponse(String id, String code, String name, LocalDateTime createdAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.createdAt = createdAt;
    }

    public NetworkResponse(String code) {
        this.code = code;
    }

    public String getOvsName() {
        return "ovs-" + code;
    }
}