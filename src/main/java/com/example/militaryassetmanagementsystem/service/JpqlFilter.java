package com.example.militaryassetmanagementsystem.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tiny builder for JPQL queries with optional filters. Only adds a condition when the filter is present,
 * so we never rely on "(:p is null or ...)" tricks, and always uses bound parameters (no SQL injection).
 */
public final class JpqlFilter {

    private final String select;
    private final List<String> conditions = new ArrayList<>();
    private final Map<String, Object> params = new LinkedHashMap<>();
    private String tail = "";

    public JpqlFilter(String select) {
        this.select = select;
    }

    public JpqlFilter and(String condition) {
        conditions.add(condition);
        return this;
    }

    public JpqlFilter and(String condition, String param, Object value) {
        conditions.add(condition);
        params.put(param, value);
        return this;
    }

    public JpqlFilter param(String name, Object value) {
        params.put(name, value);
        return this;
    }

    public JpqlFilter groupBy(String groupBy) {
        tail += " group by " + groupBy;
        return this;
    }

    public JpqlFilter orderBy(String orderBy) {
        tail += " order by " + orderBy;
        return this;
    }

    public String jpql() {
        return select + (conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions)) + tail;
    }

    public <T> List<T> list(EntityManager em, Class<T> type, int limit) {
        TypedQuery<T> query = em.createQuery(jpql(), type);
        params.forEach(query::setParameter);
        if (limit > 0) query.setMaxResults(limit);
        return query.getResultList();
    }
}
