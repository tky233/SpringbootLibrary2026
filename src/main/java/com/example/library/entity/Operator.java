package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * 操作员（图书管理员）
 */
@Entity
@DiscriminatorValue("操作员")
public class Operator extends User {

    private static final long serialVersionUID = 1L;

    /** 负责区域 */
    @Column(name = "area", length = 255)
    private String area;

    /** 职务 */
    @Column(name = "duty", length = 255)
    private String duty;

    @Override
    public String[] hasPermission() {
        return new String[]{
                "ai:search", "ai:rules",
                "book:list", "book:add", "book:edit", "book:scrap", "book:copy",
                "borrow", "return", "myLoans", "myReservations", "reservation:manage"
        };
    }

    @Override
    public String getRole() {
        return "操作员";
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    public String getDuty() {
        return duty;
    }

    public void setDuty(String duty) {
        this.duty = duty;
    }
}