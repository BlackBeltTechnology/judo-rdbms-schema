package hu.blackbelt.judo.rdbms.schema.cli;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: CLI
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 * 
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 * 
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import com.lexicalscope.jewel.cli.Option;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;
import java.sql.SQLException;

public interface DatabaseParameters {

    @Option(longName = {"dbType", "JUDO_DB_TYPE"}, shortName = "t",
            defaultToNull = true,
            description = "DataBase type. Possible values: [ hsqldb | postgresql ]")
    String dbType();

    @Option(longName = {"jdbcUrl", "JUDO_DB_NAME"}, shortName = "n",
            defaultToNull = true,
            description = "JDBC Url. If it is set nom dbName, dbHost and dbPort and dbHost will be used.")
    String jdbcUrl();

    @Option(longName = {"dbUser", "JUDO_DB_USER"}, shortName = "u",
            defaultToNull = true,
            description = "Defines the user name of database used to connect.")
    String dbUser();

    @Option(longName = {"dbPassword", "JUDO_DB_PASSWORD"}, shortName = "p",
            defaultToNull = true,
            description = "Defines the password of datavase used to connect.")
    String dbPassword();

    String COLON = ":";
    static DataSource createDatasourceFroParameters(DatabaseParameters params) throws SQLException {
        try {
            Class.forName("org.hsqldb.jdbcDriver");
            Class.forName("org.postgresql.Driver");
        } catch (Exception e) {
            throw new SQLException("ERROR: failed to load JDBC driver.", e);
        }

        HikariConfig config = new HikariConfig();
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        config.setJdbcUrl(params.jdbcUrl());

        if ("hsqldb".equals(params.dbType())) {
            String user = "sa";
            String password = "";
            if (params.dbUser() != null && !params.dbUser().trim().equals("")) {
                user = params.dbUser();
            }
            if (params.dbPassword() != null && !params.dbPassword().trim().equals("")) {
                password = params.dbPassword();
            }
            config.setUsername(user);
            config.setPassword(password);
        } else if ("postgresql".equals(params.dbType())) {
            if (params.dbUser() == null || params.dbUser().trim().equals("")) {
                System.out.println("user is mandatory for postgresql");
            }
            if (params.dbPassword() == null || params.dbPassword().trim().equals("")) {
                System.out.println("password is mandatory for postgresql");
            }
            config.setUsername(params.dbUser());
            config.setPassword(params.dbPassword());
        }
        return new HikariDataSource(config);
    }

}
