package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDate;

/**
 * 管理员
 */
@Entity
@DiscriminatorValue("管理员")
public class Admin extends User {

    private static final long serialVersionUID = 1L;

    /** 权限等级 */
    @Column(name = "permissionLevel")
    private Integer permissionLevel;

    /** 入职时间 */
    @Column(name = "entryTime")
    private LocalDate entryTime;

    @Override
    public String[] hasPermission() {
        return new String[]{
                "ai:search", "ai:rules",
                "user:query", "loan:query", "stats", "borrow", "return", "review",
                "myLoans", "myReservations", "reservation:manage", "log:query"
        };
    }

    @Override
    public String getRole() {
        return "管理员";
    }

    public Integer getPermissionLevel() {
        return permissionLevel;
    }

    public void setPermissionLevel(Integer permissionLevel) {
        this.permissionLevel = permissionLevel;
    }

    public LocalDate getEntryTime() {
        return entryTime;
    }

    public void setEntryTime(LocalDate entryTime) {
        this.entryTime = entryTime;
    }
}