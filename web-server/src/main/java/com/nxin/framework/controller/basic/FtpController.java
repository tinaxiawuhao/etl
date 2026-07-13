package com.nxin.framework.controller.basic;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.enterprisedt.net.ftp.FTPClient;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.base.FtpConverter;
import com.nxin.framework.dto.basic.DatasourceDto;
import com.nxin.framework.dto.basic.FtpDto;
import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.security.permission.PermissionQueryService;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.service.basic.FtpService;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.basic.FtpVo;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.util.Utils;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.job.entries.sftp.SFTPClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.net.InetAddress;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

@Slf4j
@SaCheckPermission(value = {"ROOT", "FTP"}, mode = SaMode.OR)
@RestController
@RequestMapping
public class FtpController {
    @Autowired
    private FtpService ftpService;
    @Autowired
    private PermissionQueryService permissionQueryService;
    @Autowired
    private PermissionService permissionService;
    @Value("${dev.dir}")
    private String devDir;
    private static final BeanConverter<FtpVo, Ftp> ftpConverter = new FtpConverter();
    private final static String FTP = "FTP";

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_FTP, code = "#id")
    @GetMapping("/ftp/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        Ftp ftp = ftpService.one(id);
        if (ftp != null) {
            return ResponseEntity.ok(ftpConverter.convert(ftp));
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/ftpPage")
    public ResponseEntity<PageVo<FtpVo>> page(@RequestBody DatasourceDto ftpDto) {
        List<Long> ftpIdList = permissionQueryService.readableFtpIds();
        IPage<Ftp> ftpIPage = ftpService.search(ftpDto.getProjectId(), ftpIdList, ftpDto.getPayload(), ftpDto.getPageNo(), ftpDto.getPageSize());
        return ResponseEntity.ok(new PageVo<>(ftpIPage.getTotal(), ftpConverter.convert(ftpIPage.getRecords())));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#ftpDto.projectId")
    @PostMapping("/ftpList")
    public ResponseEntity<List<FtpVo>> list(@RequestBody FtpDto ftpDto) {
        return ResponseEntity.ok(ftpConverter.convert(ftpService.all(ftpDto.getProjectId(), ftpDto.getCategory())));
    }

    @PostMapping("/ftp")
    public ResponseEntity<?> save(@RequestBody FtpDto ftpDto) {
        if (ftpDto.getId() != null) {
            permissionService.checkPermission(ftpDto.getId().toString(), Constant.RESOURCE_CATEGORY_FTP, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
        } else {
            permissionService.checkPermission(ftpDto.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
        }
        Ftp ftp = new Ftp();
        BeanUtils.copyProperties(ftpDto, ftp);
        ftpService.save(ftp);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/ftp/test")
    public ResponseEntity<?> test(@RequestBody FtpDto ftpDto) {
        if (!checkTestPermission(ftpDto.getId())) {
            return ApiResponses.badRequest(Constant.EXCEPTION_DATA);
        }
        try {
            JobMeta jobMeta = new JobMeta();
            if (FTP.equals(ftpDto.getCategory())) {
                FTPClient ftpClient = new FTPClient();
                ftpClient.setRemoteAddr(InetAddress.getByName(ftpDto.getHost()));
                ftpClient.setRemotePort(ftpDto.getPort());
                if (!Utils.isEmpty(ftpDto.getProxyHost())) {
                    ftpClient.setRemoteAddr(InetAddress.getByName(ftpDto.getProxyHost()));
                    int port = ftpDto.getProxyPort();
                    if (port != 0) {
                        ftpClient.setRemotePort(port);
                    }
                }
                // login to ftp host ...
                ftpClient.connect();
                String realUsername = ftpDto.getUsername() + (StringUtils.hasLength(ftpDto.getProxyHost()) ? "@" + ftpDto.getHost() : "") + (StringUtils.hasLength(ftpDto.getProxyUsername()) ? " " + ftpDto.getProxyUsername() : "");
                String realPassword = Utils.resolvePassword(jobMeta, ftpDto.getPassword()) + (StringUtils.hasLength(ftpDto.getProxyHost()) ? " " + Utils.resolvePassword(jobMeta, ftpDto.getProxyPassword()) : "");
                // login now ...
                ftpClient.login(realUsername, realPassword);
                ftpClient.pwd();
            } else {
                if (Boolean.TRUE.equals(ftpDto.getUsePrivateKey())) {
                    String sshFilePath = devDir.concat(File.separator).concat(Constant.SSH_PATH).concat(File.separator).concat(ftpDto.getProjectId().toString());
                    File sshFileFolder = new File(sshFilePath);
                    if (!sshFileFolder.exists()) {
                        sshFileFolder.mkdirs();
                    }
                    String uuid = UUID.randomUUID().toString();
                    File ssh = new File(sshFilePath.concat(File.separator).concat(uuid));
                    Files.write(ssh.toPath(), ftpDto.getPrivateKey().getBytes(Charset.defaultCharset()));
                    ftpDto.setPrivateKey(ssh.getPath());
                }
                SFTPClient sftpclient;
                try {
                    sftpclient = new SFTPClient(InetAddress.getByName(ftpDto.getHost()), ftpDto.getPort() != null ? ftpDto.getPort() : 22, ftpDto.getUsername(), ftpDto.getPrivateKey(), ftpDto.getPrivateKeyPassword());
                } catch (Throwable e) {
                    throw new Exception(e);
                } finally {
                    if (Boolean.TRUE.equals(ftpDto.getUsePrivateKey())) {
                        File ssh = new File(ftpDto.getPrivateKey());
                        ssh.delete();
                    }
                }
                if (StringUtils.hasLength(ftpDto.getProxyHost())) {
                    sftpclient.setProxy(ftpDto.getProxyHost(), String.valueOf(ftpDto.getProxyPort()), ftpDto.getProxyUsername(), Utils.resolvePassword(jobMeta, ftpDto.getProxyPassword()), ftpDto.getProxyCategory());
                }
                sftpclient.login(Utils.resolvePassword(jobMeta, ftpDto.getPassword()));
            }
            return ResponseEntity.ok(Boolean.TRUE);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            return ApiResponses.badGateway(Constant.EXCEPTION_FTP_CONNECTION);
        }
    }

    private boolean checkTestPermission(Long id) {
        if (id != null) {
            permissionService.checkPermission(id.toString(), Constant.RESOURCE_CATEGORY_FTP, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
            return true;
        }
        return true;
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_FTP, code = "#id", privilege = ResourcePrivilege.WRITE)
    @DeleteMapping("/ftp/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        Ftp persisted = ftpService.one(id);
        if (persisted != null) {
            persisted.setStatus(Constant.INACTIVE);
            ftpService.updateById(persisted);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }
}
