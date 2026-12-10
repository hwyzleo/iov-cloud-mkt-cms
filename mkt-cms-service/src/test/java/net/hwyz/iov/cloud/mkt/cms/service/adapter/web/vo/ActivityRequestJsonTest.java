package net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.hwyz.iov.cloud.mkt.cms.service.adapter.web.vo.request.ActivityRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 活动请求体 JSON 反序列化回归（含富文本内嵌 img）。
 *
 * @author hwyz_leo
 */
@DisplayName("活动请求体反序列化")
class ActivityRequestJsonTest {

    @Test
    @DisplayName("含内嵌 img 的正文与 ISO 时间可被 Spring Boot Jackson 解析")
    void deserializeBodyWithImages() throws Exception {
        ObjectMapper mapper = Jackson2ObjectMapperBuilder.json()
                .modules(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
                .build();
        String json = new String(("""
                {"title":"冬季车主开放日","summary":null,"regionText":"上海",
                 "startAt":"2026-12-20T06:00:00.000Z","endAt":"2026-12-20T09:00:00.000Z",
                 "commentable":true,"likeable":true,"lockVersion":0,
                 "images":[{"url":"https://openiov-1471221926.cos.ap-guangzhou.myqcloud.com/a.jpg",
                            "width":1200,"height":800,"mime":"image/jpeg","size":123456}],
                 "body":"自从有了车，生活发生了哪些改变？<p><img src=\\"https://openiov-1471221926.cos.ap-guangzhou.myqcloud.com/b.jpg\\" alt=\\"活动图片\\"></p>"}
                """).getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
        ActivityRequest request = mapper.readValue(json, ActivityRequest.class);
        assertNotNull(request.getStartAt());
        assertEquals(1, request.getImages().size());
        assertEquals("https://openiov-1471221926.cos.ap-guangzhou.myqcloud.com/a.jpg",
                request.getImages().get(0).getUrl());
    }
}
