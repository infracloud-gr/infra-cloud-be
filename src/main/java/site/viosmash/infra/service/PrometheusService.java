package site.viosmash.infra.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
public class PrometheusService {

    @Autowired
    private RestTemplate restTemplate;

    private final ObjectMapper mapper = new ObjectMapper();

    public JsonNode queryRange(String query, String host) throws Exception {

        long end = System.currentTimeMillis() / 1000;
        long start = end - 3600;
        String url =
                String.format("http://%s/api/v1/query_range", host)
                        + "?query=" + URLEncoder.encode(
                        query,
                        StandardCharsets.UTF_8
                )
                        + "&start=" + start
                        + "&end=" + end
                        + "&step=15s";

        String response = restTemplate.getForObject(url, String.class);
        return mapper.readTree(response);
    }
}