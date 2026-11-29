package com.example.Qatu.repository;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.hibernate.resource.jdbc.spi.StatementInspector;

// Guarda el SQL que ejecuta Hibernate para comprobar cuántas consultas hace y qué pide
public class SqlCapturado implements StatementInspector {

    public static final List<String> SQL = new CopyOnWriteArrayList<>();

    @Override
    public String inspect(String sql) {
        SQL.add(sql.toLowerCase());
        return sql;
    }
}
