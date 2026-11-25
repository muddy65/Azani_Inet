package com.azani.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Opens connections to the local Azani ISP MySQL database. */
public final class DatabaseHelper {
    private static final String URL = /*"jdbc:mysql://dapP6JGuxKvqYht.root:mLDmgeVe59NSO8Sg@gateway01.eu-central-1.prod.aws.tidbcloud.com:4000/defaultdb";*/"jdbc:mysql://localhost:3306/azani_isp";
    private static final String USER = /*"dapP6JGuxKvqYht.root";*/"muddy";
    private static final String PASSWORD = /*"mLDmgeVe59NSO8Sg";*/"@muddy";

    private DatabaseHelper() {}

    public static Connection getConnection() throws SQLException {
        /*
         * Environment and .env lookup intentionally disabled. The direct local
         * database settings above are used for this application run.
         * Previous lookup: loadEnvFile(), then read DB_URL, DB_USER, DB_PASSWORD.
         */
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(URL, USER, PASSWORD);
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC Driver is missing from the classpath.", e);
        }
    }
}
