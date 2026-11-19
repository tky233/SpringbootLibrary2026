package com.example.library.dto;

import com.example.library.entity.Admin;
import com.example.library.entity.Operator;
import com.example.library.entity.Student;
import com.example.library.entity.Teacher;
import com.example.library.entity.User;
import com.example.library.util.MenuConfig;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 用户信息（返回给前端，不含密码）
 */
public class UserInfo {

    private String id;
    private String name;
    private String role;
    private String phone;
    private String major;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime loginTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    // 管理员
    private Integer permissionLevel;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate entryTime;

    // 操作员
    private String area;
    private String duty;

    // 学生 / 教师
    private String grade;
    private String college;
    private String title;

    /** 当前角色的权限编码 */
    private String[] permissions;

    /** 首页功能卡 */
    private List<Map<String, Object>> cards;

    public static UserInfo of(User user) {
        if (user == null) {
            return null;
        }
        UserInfo info = new UserInfo();
        info.setId(user.getId());
        info.setName(user.getName());
        info.setRole(user.getRole());
        info.setPhone(user.getPhone());
        info.setMajor(user.getMajor());
        info.setLoginTime(user.getLoginTime());
        info.setCreateTime(user.getCreateTime());
        info.setPermissions(user.hasPermission());
        info.setCards(MenuConfig.cardsOf(user));
        if (user instanceof Admin admin) {
            info.setPermissionLevel(admin.getPermissionLevel());
            info.setEntryTime(admin.getEntryTime());
        } else if (user instanceof Operator operator) {
            info.setArea(operator.getArea());
            info.setDuty(operator.getDuty());
        } else if (user instanceof Teacher teacher) {
            info.setCollege(teacher.getCollege());
            info.setTitle(teacher.getTitle());
        } else if (user instanceof Student student) {
            info.setGrade(student.getGrade());
            info.setCollege(student.getCollege());
        }
        return info;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public LocalDateTime getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(LocalDateTime loginTime) {
        this.loginTime = loginTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String[] getPermissions() {
        return permissions;
    }

    public void setPermissions(String[] permissions) {
        this.permissions = permissions;
    }

    public List<Map<String, Object>> getCards() {
        return cards;
    }

    public void setCards(List<Map<String, Object>> cards) {
        this.cards = cards;
    }
}