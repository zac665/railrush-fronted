package com.railrush.common.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    //生成密钥
    private SecretKey getKey(){
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    //生成token
    public String generateToken(Long userId,String phone,String role){
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .claim("phone", phone)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getKey())
                .compact();//序列化为字符串
    }

    //解析token
    public Claims parseToken(String token){
        return Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();//Base64Url 解码 Payload，反序列化为 Claims 对象
    }

    //从token中获取用户id
    public Long getUserId(String token){
        return Long.parseLong(parseToken(token).getSubject());
    }
    //从token中获取用户角色
    public String getRole(String token){
        return parseToken(token).get("role", String.class);
    }
    //校验 Token 是否有效
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
