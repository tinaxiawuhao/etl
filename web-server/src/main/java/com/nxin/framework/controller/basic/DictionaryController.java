package com.nxin.framework.controller.basic;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.base.DictionaryConverter;
import com.nxin.framework.converter.bean.base.DictionaryItemConverter;
import com.nxin.framework.dto.basic.DictionaryDto;
import com.nxin.framework.entity.basic.Dictionary;
import com.nxin.framework.entity.basic.DictionaryItem;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.service.basic.DictionaryItemService;
import com.nxin.framework.service.basic.DictionaryService;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.basic.DictionaryItemVo;
import com.nxin.framework.vo.basic.DictionaryVo;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping
public class DictionaryController {
    @Autowired
    private DictionaryService dictionaryService;
    @Autowired
    private DictionaryItemService dictionaryItemService;

    private static final BeanConverter<DictionaryVo, Dictionary> dictionaryConverter = new DictionaryConverter();
    private static final BeanConverter<DictionaryItemVo, DictionaryItem> dictionaryItemConverter = new DictionaryItemConverter();

    @SaCheckPermission(value = {"ROOT", "DICTIONARY"}, mode = SaMode.OR)
    @GetMapping("/dictionary/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        Dictionary dictionary = dictionaryService.one(id);
        if (dictionary != null) {
            List<DictionaryItem> dictionaryItems = dictionaryItemService.all(id);
            DictionaryVo dictionaryVo = dictionaryConverter.convert(dictionary);
            dictionaryVo.setDictionaryItemList(dictionaryItemConverter.convert(dictionaryItems));
            return ApiResponses.ok(dictionaryVo);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @GetMapping("/dictionaryItems/{code}")
    public ResponseEntity<?> dictionaryItems(@PathVariable String code) {
        Dictionary dictionary = dictionaryService.one(code);
        if (dictionary != null) {
            List<DictionaryItem> dictionaryItems = dictionaryItemService.all(dictionary.getId());
            return ApiResponses.ok(dictionaryItemConverter.convert(dictionaryItems));
        }
        return ApiResponses.ok(Collections.emptyList());
    }

    @SaCheckPermission(value = {"ROOT", "DICTIONARY"}, mode = SaMode.OR)
    @PostMapping("/dictionaries")
    public ResponseEntity<?> page(@RequestBody DictionaryDto dictionaryDto) {
        IPage<Dictionary> dictionaryIPage = dictionaryService.search(dictionaryDto.getPayload(), dictionaryDto.getPageNo(), dictionaryDto.getPageSize());
        return ApiResponses.ok(new PageVo<>(dictionaryIPage.getTotal(), dictionaryConverter.convert(dictionaryIPage.getRecords())));
    }

    @SaCheckPermission(value = {"ROOT", "DICTIONARY"}, mode = SaMode.OR)
    @PostMapping("/dictionary")
    public ResponseEntity<?> save(@RequestBody DictionaryDto dictionaryDto) {
        Dictionary dictionary = new Dictionary();
        BeanUtils.copyProperties(dictionaryDto, dictionary);
        List<DictionaryItem> dictionaryItems = dictionaryDto.getDictionaryItemList().stream().map(dto -> {
            DictionaryItem dictionaryItem = new DictionaryItem();
            BeanUtils.copyProperties(dto, dictionaryItem, "id");
            return dictionaryItem;
        }).collect(Collectors.toList());
        dictionaryService.save(dictionary, dictionaryItems);
        return ApiResponses.ok(dictionaryConverter.convert(dictionary));
    }

    @SaCheckPermission(value = {"ROOT", "DICTIONARY"}, mode = SaMode.OR)
    @DeleteMapping("/dictionary/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        Dictionary persisted = dictionaryService.one(id);
        if (persisted != null) {
            dictionaryService.delete(persisted);
            return ApiResponses.ok(null);
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }
}
