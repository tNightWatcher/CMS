package com.xinyuan.cms;

import com.xinyuan.cms.config.UiProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 工作台 UI 配置项单元测试。
 */
class UiPropertiesTest {

    @Test
    void pageSizeDefaults_shouldBe20AndStandardOptions() {
        UiProperties props = new UiProperties();

        assertEquals(20, props.getPageSizeDefault());
        assertEquals(List.of(10, 20, 50, 100), props.getPageSizeOptions());
        assertEquals(20, props.effectivePageSizeDefault());
    }

    @Test
    void effectivePageSizeDefault_shouldFallbackTo20WhenNonPositive() {
        UiProperties props = new UiProperties();
        props.setPageSizeDefault(0);
        assertEquals(20, props.effectivePageSizeDefault());

        props.setPageSizeDefault(-5);
        assertEquals(20, props.effectivePageSizeDefault());

        props.setPageSizeDefault(50);
        assertEquals(50, props.effectivePageSizeDefault());
    }

    @Test
    void effectivePageSizeMax_shouldDefault500AndFallbackWhenNonPositive() {
        UiProperties props = new UiProperties();
        assertEquals(500, props.getPageSizeMax());
        assertEquals(500, props.effectivePageSizeMax());

        props.setPageSizeMax(0);
        assertEquals(500, props.effectivePageSizeMax());

        props.setPageSizeMax(-1);
        assertEquals(500, props.effectivePageSizeMax());

        props.setPageSizeMax(200);
        assertEquals(200, props.effectivePageSizeMax());
    }

    @Test
    void effectiveMaxTabs_shouldFallbackTo1WhenNonPositive() {
        UiProperties props = new UiProperties();
        props.setMaxTabs(0);
        assertEquals(1, props.effectiveMaxTabs());
        props.setMaxTabs(5);
        assertEquals(5, props.effectiveMaxTabs());
    }
}
