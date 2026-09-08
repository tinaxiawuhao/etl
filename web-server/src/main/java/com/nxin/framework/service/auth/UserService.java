package com.nxin.framework.service.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.auth.User;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.auth.UserMapper;
import com.nxin.framework.security.auth.LoginContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Slf4j
@Service
public class UserService extends ServiceImpl<UserMapper, User> {

    @Autowired
    private PrivilegeService privilegeService;
    @Autowired
    private ResourceService resourceService;
    @Autowired
    private PasswordService passwordService;
    @Autowired
    private LoginContext loginContext;

    @Value("${init.password}")
    private String password;

    public User one(Long id) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getId, id);
        queryWrapper.eq(User::getStatus, Constant.ACTIVE);
        return getBaseMapper().selectOne(queryWrapper);
    }

    public User one(String email) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getStatus, Constant.ACTIVE);
        queryWrapper.eq(User::getEmail, email);
        return getBaseMapper().selectOne(queryWrapper);
    }

    /** 按 email 查用户（不限状态，含被锁/停用），用于 SSO 同步时判断是否已存在。 */
    public User oneIncludeInactive(String email) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getEmail, email);
        queryWrapper.last("limit 1");
        return getBaseMapper().selectOne(queryWrapper);
    }

    public List<User> findByEmail(List<String> emailList) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getStatus, Constant.ACTIVE);
        queryWrapper.in(User::getEmail, emailList);
        return getBaseMapper().selectList(queryWrapper);
    }

    public List<User> findByResource(String resourceCode, String resourceCategory, String resourceLevel, String rw) {
        List<User> users = getBaseMapper().findByResource(resourceCode, resourceCategory, resourceLevel, rw);
        User user = one(loginContext.requiredUsername());
        if (resourceService.isRoot(user.getId()) && users.stream().noneMatch(item -> item.getId().equals(user.getId()))) {
            users.add(user);
        }
        return users;
    }

    public List<User> findProjectMembersWithoutLoginContext(Long projectId) {
        return getBaseMapper().findByResource(
                projectId.toString(),
                Constant.RESOURCE_CATEGORY_PROJECT,
                Constant.RESOURCE_LEVEL_BUSINESS,
                null
        );
    }

    public List<User> findByPrivilegeAndRw(Long privilegeId, String rw) {
        return getBaseMapper().findByPrivilegeAndRw(privilegeId, rw);
    }

    public IPage<User> search(String name, int pageNo, int pageSize) {
        Page<User> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getStatus, Constant.ACTIVE);
        if (StringUtils.hasLength(name)) {
            queryWrapper.likeRight(User::getName, name);
        }
        return getBaseMapper().selectPage(page, queryWrapper);
    }

    public User lock(User user) {
        user.setStatus(Constant.LOCKED);
        save(user);
        return user;
    }

    @Transactional
    public User close(User user) {
        privilegeService.deletePrivilegesByUserId(user.getId());
        user.setStatus(Constant.INACTIVE);
        save(user);
        return user;
    }

    public boolean save(User user) {
        if (user.getId() != null) {
            user.setModifier(loginContext.currentUsername());
            return getBaseMapper().updateById(user) > 0;
        }
        user.setCreator(loginContext.currentUsername());
        user.setModifier(loginContext.currentUsername());
        user.setPassword(passwordService.encode(password));
        user.setStatus(Constant.ACTIVE);
        user.setVersion(1);
        return getBaseMapper().insert(user) > 0;
    }
}
