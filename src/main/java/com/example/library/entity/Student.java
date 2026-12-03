package com.example.library.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * 学生
 */
@Entity
@DiscriminatorValue("学生")
public class Student extends User {

    private static final long serialVersionUID = 1L;

    /** 年级 */
    @Column(name = "grade", length = 255)
    private String grade;

    /** 所属学院 */
    @Column(name = "college", length = 255)
    private String college;

    @Override
    public String[] hasPermission() {
        return new String[]{"ai:search", "ai:rules", "borrow", "return", "myLoans", "myReservations"};
    }

    @Override
    public String getRole() {
        return "学生";
    }

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
    }

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college;
    }
}