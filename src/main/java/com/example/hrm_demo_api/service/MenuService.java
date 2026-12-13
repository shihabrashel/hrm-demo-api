package com.example.hrm_demo_api.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.hrm_demo_api.dto.menu.MenuResponse;
import com.example.hrm_demo_api.entity.Menu;
import com.example.hrm_demo_api.repository.MenuRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class MenuService {

    private final MenuRepository menuRepository;

    public MenuService(MenuRepository menuRepository) {

        this.menuRepository = menuRepository;
    }
    @Cacheable(cacheNames = "menus", key = "'hr-admin'")
    public List<MenuResponse> getMenus() {
        List<Menu> menus = menuRepository.findAllByActiveTrueOrderBySortOrderAscIdAsc();
        Map<Long, List<Menu>> menusByParent = new HashMap<>();

        for (Menu menu : menus) {
            menusByParent.computeIfAbsent(menu.getParentId(), key -> new ArrayList<>())
                    .add(menu);
        }

        return buildChildren(null, menusByParent);
    }

    private List<MenuResponse> buildChildren(Long parentId, Map<Long, List<Menu>> menusByParent) {
        return menusByParent.getOrDefault(parentId, List.of()).stream()
                .map(menu -> new MenuResponse(
                        menu.getId(),
                        menu.getCode(),
                        menu.getName(),
                        menu.getNavigateUrl(),
                        menu.getIcon(),
                        menu.getSortOrder(),
                        buildChildren(menu.getId(), menusByParent)
                ))
                .toList();
    }
}