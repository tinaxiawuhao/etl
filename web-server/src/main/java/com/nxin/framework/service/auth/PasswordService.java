package com.nxin.framework.service.auth;

import cn.hutool.crypto.digest.BCrypt;
import org.springframework.stereotype.Service;

@Service
public class PasswordService {

    public String encode(String password) {
        return BCrypt.hashpw(password);
    }

    public boolean matches(String rawPassword, String encodedPassword) {
        return BCrypt.checkpw(rawPassword, encodedPassword);
    }
}
