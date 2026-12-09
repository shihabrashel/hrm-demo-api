package com.example.hrm_demo_api.repository;

import java.util.List;

import com.example.hrm_demo_api.entity.Menu;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuRepository extends JpaRepository<Menu, Long> {

    List<Menu> findAllByActiveTrueOrderBySortOrderAscIdAsc();
}