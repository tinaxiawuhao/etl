package com.nxin.framework.controller.auth;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.auth.UserConverter;
import com.nxin.framework.dto.CrudDto;
import com.nxin.framework.dto.auth.UserDto;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.service.auth.UserService;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.auth.UserVo;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@SaCheckPermission(value = {"ROOT", "SETTING"}, mode = SaMode.OR)
@RestController
@RequestMapping
public class UserController {
    @Autowired
    private UserService userService;

    private final static BeanConverter<UserVo, User> userConverter = new UserConverter();

    @GetMapping("/user/{id}")
    public ResponseEntity<?> one(@PathVariable("id") Long id) {
        User targetUser = userService.one(id);
        if (targetUser != null) {
            return ResponseEntity.ok(userConverter.convert(targetUser));
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/users")
    public ResponseEntity<PageVo<UserVo>> users(@RequestBody CrudDto crudDto) {
        IPage<User> userPage = userService.search(crudDto.getPayload(), crudDto.getPageNo(), crudDto.getPageSize());
        return ResponseEntity.ok(new PageVo<>(userPage.getTotal(), userConverter.convert(userPage.getRecords())));
    }

    @PostMapping("/user")
    public ResponseEntity<?> save(@RequestBody UserDto userDto) {
        User user = new User();
        BeanUtils.copyProperties(userDto, user, "version", "password");
        userService.save(user);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/user/{id}")
    public ResponseEntity<?> lock(@PathVariable("id") Long id) {
        User persist = userService.one(id);
        if (persist != null) {
            userService.lock(persist);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
    }

    @DeleteMapping("/user/{id}")
    public ResponseEntity<?> delete(@PathVariable("id") Long id) {
        User persist = userService.one(id);
        if (persist != null) {
            userService.close(persist);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
    }
}
