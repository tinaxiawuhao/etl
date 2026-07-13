package com.nxin.framework.service.kettle.options.provider;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import com.nxin.framework.service.kettle.options.KettleOptionProvider;
import org.pentaho.di.trans.steps.excelinput.SpreadSheetType;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Excel Input 节点支持的工作簿引擎。
 * 决定用哪个库解析 Excel/ODS 文件。
 */
@Component
public class ExcelInputSpreadsheetTypeOptionProvider implements KettleOptionProvider {
    @Override
    public String key() {
        return "excel-input.spreadsheet-types";
    }

    @Override
    public List<KettleOptionItem> options() {
        return Arrays.stream(SpreadSheetType.values())
                .map(type -> new KettleOptionItem(
                        labelFor(type),
                        type.name(),
                        descriptionFor(type)
                ))
                .toList();
    }

    private static String labelFor(SpreadSheetType type) {
        return switch (type) {
            case JXL -> "JXL（旧版）";
            case POI -> "POI（标准）";
            case SAX_POI -> "SAX+POI（流式）";
            case ODS -> "LibreOffice ODS";
        };
    }

    private static String descriptionFor(SpreadSheetType type) {
        return switch (type) {
            case JXL -> "JExcelApi，仅支持老版本 xls 文件，体积小但已停止维护。";
            case POI -> "Apache POI 标准模式，适合中等体积 xls/xlsx 文件。";
            case SAX_POI -> "SAX 流式读取 + POI，内存占用极低，适合大文件。";
            case ODS -> "OpenDocument Spreadsheet，处理 LibreOffice/OpenOffice 的 ODS 文件。";
        };
    }
}
