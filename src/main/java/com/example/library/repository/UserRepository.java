package com.example.library.repository;

import com.example.library.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String>, JpaSpecificationExecutor<User> {

    Optional<User> findFirstByNameAndPassword(String name, String password);

    boolean existsByName(String name);

    boolean existsByPhone(String phone);

    Optional<User> findFirstByName(String name);

    @Query("select distinct u.major from User u where u.major is not null and u.major <> '' order by u.major")
    List<String> findDistinctMajors();

    /** role 是继承的鉴别列，不是实体属性，统计时使用原生 SQL（也避免误改老师提供的表） */
    @Query(value = "select role, count(*) from user group by role", nativeQuery = true)
    List<Object[]> countGroupByRole();

    @Query(value = "select count(*) from user where role = :role", nativeQuery = true)
    long countByRoleName(@Param("role") String role);
}