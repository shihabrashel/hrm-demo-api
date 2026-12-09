package com.example.hrm_demo_api.config;

import java.util.List;

import com.example.hrm_demo_api.dto.menu.MenuResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableCaching
public class MenuCacheConfig {

    @Bean
    public RedisCacheManagerBuilderCustomizer menuCacheCustomizer(
            @Value("${app.cache.menu-ttl}") String menuTtl
    ) {
        var mapper = JsonMapper.builder().build();
        var menuListType = mapper.getTypeFactory()
                .constructCollectionType(List.class, MenuResponse.class);
        var serializer = new JacksonJsonRedisSerializer<List<MenuResponse>>(mapper, menuListType);

        var menuCache = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(DurationStyle.detectAndParse(menuTtl))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(serializer)
                )
                .disableCachingNullValues();

        return builder -> builder.withCacheConfiguration("menus", menuCache);
    }
}