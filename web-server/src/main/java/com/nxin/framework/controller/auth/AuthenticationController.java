package com.nxin.framework.controller.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.nxin.framework.dto.auth.AuthDto;
import com.nxin.framework.entity.auth.Resource;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.service.auth.LoginLogService;
import com.nxin.framework.service.auth.PasswordService;
import com.nxin.framework.service.auth.ResourceService;
import com.nxin.framework.service.auth.UserService;
import com.nxin.framework.vo.auth.AuthVo;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.util.StringUtils;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@RestController
public class AuthenticationController {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final long VERIFICATION_TTL_SECONDS = 600L;
    private static final long VERIFICATION_COOLDOWN_SECONDS = 60L;
    private static final long VERIFICATION_ATTEMPT_TTL_SECONDS = 600L;
    private static final int VERIFICATION_MAX_ATTEMPTS = 5;

    @Autowired
    private UserService userService;
    @Autowired
    private ResourceService resourceService;
    @Autowired
    private PasswordService passwordService;
    @Autowired
    private LoginLogService loginLogService;
    @jakarta.annotation.Resource
    private JavaMailSender javaMailSender;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Value("${spring.mail.from}")
    private String mailFrom;
    @Value("${spring.mail.forgotSubject}")
    private String forgotSubject;

    @PostMapping(value = "/authenticate")
    public ResponseEntity<?> authenticate(@RequestBody AuthDto authDto, HttpServletRequest request) {
        log.info("username: {}", authDto.getUsername());
        String ip = clientIp(request);
        String userAgent = request.getHeader("User-Agent");
        User user = userService.one(authDto.getUsername());
        if (user == null || !passwordService.matches(authDto.getPassword(), user.getPassword())) {
            loginLogService.record(null, authDto.getUsername(), ip, userAgent, LoginLogService.STATUS_FAILURE, "用户名或密码错误");
            return ApiResponses.badRequest(Constant.EXCEPTION_BAD_CREDENTIALS, "用户名或密码错误");
        }
        StpUtil.login(user.getEmail());
        loginLogService.record(user.getId(), user.getEmail(), ip, userAgent, LoginLogService.STATUS_SUCCESS, null);
        return ResponseEntity.ok(AuthVo.builder()
                .token(StpUtil.getTokenValue())
                .username(user.getEmail())
                .authorities(authorities(user))
                .build());
    }

    @PostMapping(value = "/auth/login")
    public ResponseEntity<?> login(@RequestBody AuthDto authDto, HttpServletRequest request) {
        return authenticate(authDto, request);
    }

    @PostMapping(value = "/auth/logout")
    public ResponseEntity<Void> logout() {
        try {
            StpUtil.logout();
        } catch (Exception e) {
            // token 已过期或无效时，无需额外处理，直接返回成功
            log.debug("Logout skipped: {}", e.getMessage());
        }
        return ResponseEntity.ok().build();
    }

    @GetMapping(value = "/auth/codes")
    public ResponseEntity<List<String>> codes() {
        User user = userService.one(StpUtil.getLoginIdAsString());
        return ResponseEntity.ok(authorities(user));
    }

    @PostMapping("/forgot")
    public ResponseEntity<?> forgot(@RequestBody AuthDto authDto) {
        User user = userService.one(authDto.getEmail());
        if (user == null || !Objects.equals(user.getName(), authDto.getName())) {
            return ResponseEntity.ok().build();
        }
        String cooldownKey = verificationCooldownKey(user.getEmail());
        Boolean cooldownCreated = stringRedisTemplate.opsForValue().setIfAbsent(cooldownKey, "1", VERIFICATION_COOLDOWN_SECONDS, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(cooldownCreated)) {
            return ResponseEntity.ok().build();
        }
        String code = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        stringRedisTemplate.opsForValue().set(verificationKey(user.getEmail()), code, VERIFICATION_TTL_SECONDS, TimeUnit.SECONDS);
        stringRedisTemplate.delete(verificationAttemptKey(user.getEmail()));
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject(forgotSubject);
        message.setText("验证码为: " + code);
        javaMailSender.send(message);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset")
    public ResponseEntity<?> reset(@RequestBody AuthDto authDto) {
        User user = userService.one(authDto.getEmail());
        if (user == null) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        String attemptKey = verificationAttemptKey(user.getEmail());
        String attempts = stringRedisTemplate.opsForValue().get(attemptKey);
        if (StringUtils.hasLength(attempts) && Integer.parseInt(attempts) >= VERIFICATION_MAX_ATTEMPTS) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        }
        String code = stringRedisTemplate.opsForValue().get(verificationKey(user.getEmail()));
        if (StringUtils.hasLength(code) && code.equals(authDto.getCode())) {
            user.setPassword(passwordService.encode(authDto.getPassword()));
            user.setModifier(authDto.getUsername());
            userService.save(user);
            stringRedisTemplate.delete(verificationKey(user.getEmail()));
            stringRedisTemplate.delete(verificationAttemptKey(user.getEmail()));
            stringRedisTemplate.delete(verificationCooldownKey(user.getEmail()));
            StpUtil.login(user.getEmail());
            AuthVo authVo = AuthVo.builder()
                    .token(StpUtil.getTokenValue())
                    .username(user.getEmail())
                    .authorities(authorities(user))
                    .build();
            return ResponseEntity.ok(authVo);
        }
        Long failedAttempts = stringRedisTemplate.opsForValue().increment(attemptKey);
        if (failedAttempts != null && failedAttempts == 1L) {
            stringRedisTemplate.expire(attemptKey, VERIFICATION_ATTEMPT_TTL_SECONDS, TimeUnit.SECONDS);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/password")
    public ResponseEntity<?> changePwd(@RequestBody AuthDto authDto) {
        User user = userService.one(StpUtil.getLoginIdAsString());
        if (!StringUtils.hasLength(authDto.getOldPassword()) || !passwordService.matches(authDto.getOldPassword(), user.getPassword())) {
            return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
        }
        user.setPassword(passwordService.encode(authDto.getPassword()));
        user.setModifier(StpUtil.getLoginIdAsString());
        userService.save(user);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthVo> me() {
        User user = userService.one(StpUtil.getLoginIdAsString());
        return ResponseEntity.ok(AuthVo.builder().username(user.getEmail()).name(user.getName()).build());
    }

    @GetMapping("/user/info")
    public ResponseEntity<Map<String, Object>> userInfo() {
        User user = userService.one(StpUtil.getLoginIdAsString());
        List<String> authorities = authorities(user);
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("userId", String.valueOf(user.getId()));
        userInfo.put("username", user.getEmail());
        userInfo.put("realName", user.getName());
        userInfo.put("avatar", "");
        userInfo.put("roles", authorities);
        userInfo.put("homePath", "/analytics");
        userInfo.put("desc", "");
        userInfo.put("token", StpUtil.getTokenValue());
        return ResponseEntity.ok(userInfo);
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Map<String, String> handleValidationExceptions(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        return errors;
    }

    private List<String> authorities(User user) {
        return resourceService.findByUserId(user.getId()).stream()
                .map(Resource::getCode)
                .collect(Collectors.toList());
    }

    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
            int comma = ip.indexOf(',');
            return comma > 0 ? ip.substring(0, comma).trim() : ip.trim();
        }
        ip = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return ip.trim();
        }
        ip = request.getHeader("Proxy-Client-IP");
        if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return ip.trim();
        }
        return request.getRemoteAddr();
    }

    private String verificationKey(String email) {
        return "verification/" + email;
    }

    private String verificationCooldownKey(String email) {
        return "verification/cooldown/" + email;
    }

    private String verificationAttemptKey(String email) {
        return "verification/attempts/" + email;
    }
}
