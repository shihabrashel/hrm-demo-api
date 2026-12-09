package com.example.hrm_demo_api.controller;

import com.example.hrm_demo_api.dto.menu.MenuResponse;
import com.example.hrm_demo_api.service.MenuService;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/menus")
public class MenuController {
    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping
    @RolesAllowed("HR_ADMIN")
    public List<MenuResponse> getMenus() {
        return menuService.getMenus();
    }
}
