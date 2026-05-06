package site.viosmash.infra.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.Getter;
import org.springframework.stereotype.Service;
import site.viosmash.infra.util.enums.JwtClaims;

import javax.crypto.SecretKey;
import java.util.Map;

@Service
public class JwtService {

    private String secretKey = "9a4f2c8d3b7a1e6f45c8a0b3f267d8b1d4e6f3c8a9d2b5f8e3a9c8b5f6v8a3d9";

    public String generateToken(Map<String, Object> claims) {
        String token = Jwts.builder()
                .addClaims(claims)
                .signWith(getSigningKey())
                .compact();
        return token;
    }

    public Boolean isExpired(String token) {
        Long expiredAt = (Long) extractClaim(JwtClaims.EXPIRED, token);
        return System.currentTimeMillis() > expiredAt;
    }


    public Object extractClaim(String claim, String token) {
        Claims claims = Jwts.parserBuilder().setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
        return claims.get(claim);
    }


    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}