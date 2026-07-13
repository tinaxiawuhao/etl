package com.nxin.framework.config;

import com.nxin.framework.converter.kettle.ConvertFactory;
import com.nxin.framework.enums.Constant;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.stereotype.Component;

import java.io.File;

@Slf4j
@Component
public class StartListener implements ApplicationListener<ContextRefreshedEvent> {
    @Value("${dev.dir}")
    private String devDir;
    @Value("${attachment.dir}")
    private String attachmentDir;
    @Value("${download.dir}")
    private String downloadDir;

    @Override
    public void onApplicationEvent(@NonNull ContextRefreshedEvent contextRefreshedEvent) {
        ConvertFactory.getVariable().put(Constant.VAR_ATTACHMENT_DIR, attachmentDir);
        ConvertFactory.getVariable().put(Constant.VAR_DOWNLOAD_DIR, downloadDir);
        File dev = new File(devDir);
        if (!dev.exists()) {
            dev.mkdirs();
        }
        File attachment = new File(attachmentDir);
        if (!attachment.exists()) {
            attachment.mkdirs();
        }
        File download = new File(downloadDir);
        if (!download.exists()) {
            download.mkdirs();
        }
    }
}
