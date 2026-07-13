package com.nxin.framework.service.basic;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.FtpMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * <p>
 * FTP服务器信息 服务实现类
 * </p>
 *
 * @author jesse han
 * @since 2025-01-25
 */
@Service
public class FtpService extends ServiceImpl<FtpMapper, Ftp> {
    @Autowired
    private FtpMapper ftpMapper;

    public Ftp one(Long id) {
        return ftpMapper.selectById(id);
    }

    public List<Ftp> all(Long projectId, String category) {
        LambdaQueryWrapper<Ftp> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Ftp::getStatus, Constant.ACTIVE);
        queryWrapper.eq(Ftp::getProjectId, projectId);
        if (StringUtils.hasLength(category)) {
            queryWrapper.eq(Ftp::getCategory, category);
        }
        return ftpMapper.selectList(queryWrapper);
    }
}
