package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * 教师
 */
@Entity
@DiscriminatorValue("教师")
public class Teacher extends User {

    private static final long serialVersionUID = 1L;

    /** 所属学院 */
    @Column(name = "college", length = 255)
    private String college;

    /** 职称 */
    @Column(name = "title", length = 255)
    private String title;

    @Override
    public String[] hasPermission() {
        return new String[]{"ai:search", "ai:rules", "borrow", "return", "myLoans", "myReservations", "recommend"};
    }

    @Override
    public String getRole() {
        return "教师";
    }

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}