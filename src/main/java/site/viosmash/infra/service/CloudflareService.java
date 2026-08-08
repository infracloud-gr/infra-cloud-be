package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import site.viosmash.infra.dto.request.CloudflareRequest;
import site.viosmash.infra.dto.response.CloudflareResponse;
import site.viosmash.infra.dto.response.CloudflareWrapper;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class CloudflareService {

    @Value("${app.cloudflare.api-key}")
    @NonFinal
    String cloudflareApiKey;

    @Value("${app.cloudflare.api-url}")
    @NonFinal
    String cloudflareApiUrl;

    RestTemplate restTemplate;

    public void createDomain(CloudflareRequest request) {
        CloudflareWrapper.ResponseList response = getListDns();
        if (response != null && response.getSuccess()) {
            CloudflareResponse dnsRecord = response.getResult()
                    .stream()
                    .filter(record -> request.getName().equals(record.getName()))
                    .findFirst()
                    .orElse(null);

            if (dnsRecord != null) {
                log.error("Prefix domain {} which has already existed", request.getName());
                return;
            }
            String endpoint = cloudflareApiUrl.endsWith("/") ? cloudflareApiUrl + "dns_records" : cloudflareApiUrl + "/dns_records";
            Object o = callApi(endpoint, HttpMethod.POST, request);
            log.info("data: {}", o);
        }
    }

    public void deleteDomain(CloudflareRequest request) {
        CloudflareWrapper.ResponseList response = getListDns();
        if (response != null && response.getSuccess()) {
            CloudflareResponse dnsRecord = response.getResult()
                    .stream()
                    .filter(record -> request.getName().equals(record.getName()))
                    .findFirst()
                    .orElse(null);

            if (dnsRecord != null) {
                CloudflareWrapper.ResponseSingle delResponse = deleteRecord(dnsRecord.getId());
                if (delResponse != null && delResponse.getSuccess()) {
                    log.info("Deleted DNS record for domain: {}", request.getName());
                }
            }
        }
    }

    private CloudflareWrapper.ResponseSingle deleteRecord(String id) {
        String endpoint = cloudflareApiUrl.endsWith("/") ? cloudflareApiUrl + "dns_records/" + id : cloudflareApiUrl + "/dns_records/" + id;
        return (CloudflareWrapper.ResponseSingle) callApi(endpoint, HttpMethod.DELETE, null);
    }

    private CloudflareWrapper.ResponseList getListDns() {
        String endpoint = cloudflareApiUrl.endsWith("/") ? cloudflareApiUrl + "dns_records" : cloudflareApiUrl + "/dns_records";
        return (CloudflareWrapper.ResponseList) callApi(endpoint, HttpMethod.GET, null);
    }

    public Object callApi(String endpoint, HttpMethod method, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Bearer " + cloudflareApiKey);
        headers.add("Content-Type", "application/json");
        org.springframework.http.HttpEntity<Object> entity = new org.springframework.http.HttpEntity<>(body, headers);

        try {
            if (method.equals(HttpMethod.GET)) {
                return restTemplate.exchange(endpoint, method, entity, CloudflareWrapper.ResponseList.class).getBody();
            } else if (method.equals(HttpMethod.POST)) {
                return restTemplate.exchange(endpoint, method, entity, CloudflareWrapper.ResponseSingle.class).getBody();
            } else if (method.equals(HttpMethod.DELETE)) {
                return restTemplate.exchange(endpoint, method, entity, CloudflareWrapper.ResponseSingle.class).getBody();
            }
            throw new IllegalArgumentException("Not support http method: " + method.name());
        } catch (Exception ex) {
           log.error("Error when call cloudflare api: {} - {} - {}", method, body, ex.getMessage());
            throw ex;
        }
    }
}
