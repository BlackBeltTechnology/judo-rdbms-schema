package hu.blackbelt.judo.rdbms.schema.cli;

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

    /*
    @Option(longName = {"dbName", "JUDO_DB_NAME"}, shortName = "n",
            defaultToNull = true,
            description = "Defines the name of data source within application. The data source dependent services will use this name to referene.")
    String dbName();

    */

    @Option(longName = {"dbUser", "JUDO_DB_USER"}, shortName = "u",
            defaultToNull = true,
            description = "Defines the user name of database used to connect.")
    String dbUser();

    @Option(longName = {"dbPassword", "JUDO_DB_PASSWORD"}, shortName = "p",
            defaultToNull = true,
            description = "Defines the password of datavase used to connect.")
    String dbPassword();

    /*
    @Option(longName = {"dbHost", "JUDO_DB_HOST"}, shortName = "h",
            defaultToNull = true,
            description = "Defines the host of database used to connect. The default value is localhost")
    String dbHost();

    @Option(longName = {"dbPort", "JUDO_DB_PORT"}, shortName = "r",
            defaultToNull = true,
            description = "Defines the port of database used to connect. the default value is depends on dbType variable. "
                    + "The dfault value is the vendor's default port. \n\t\tPostgresql: 5432\n\t\tHsqldb: 9001")
    String dbPort();
    */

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

        /*
        if ("hsqldb".equals(params.dbType())) {

            if (params.dbHost() != null && !params.dbHost().trim().equals("")) {
                String user = "sa";
                String password = "";
                if (params.dbUser() != null && !params.dbUser().trim().equals("")) {
                    user = params.dbUser();
                }
                if (params.dbPassword() != null && !params.dbPassword().trim().equals("")) {
                    password = params.dbPassword();
                }
                config.setJdbcUrl("jdbc:hsqldb:" + "hsql://" +
                        params.dbHost() + ":" + params.dbPort() + "/" + params.dbName());
                config.setUsername(user);
                config.setPassword(password);
            } else {
                config.setJdbcUrl("jdbc:hsqldb:mem:testdn");
                config.setUsername("sa");
                config.setPassword("");
            }
        } else if ("postgresql".equals(params.dbType())) {
            if (params.dbName() == null || params.dbName().trim().equals("")) {
                System.out.println("db name is mandatory for postgresql");
            }
            if (params.dbPassword() == null || params.dbPassword().trim().equals("")) {
                System.out.println("password is mandatory for postgresql");
            }
            if (params.dbPassword() == null || params.dbPassword().trim().equals("")) {
                System.out.println("password is mandatory for postgresql");
            }
            String host = "localhost";
            String port = "5432";
            if (params.dbHost() != null && !params.dbHost().trim().equals("")) {
                host = params.dbHost();
            }
            if (params.dbPort() != null && !params.dbPort().trim().equals("")) {
                port = params.dbPort();
            }

            config.setJdbcUrl("jdbc:postgresql://" + host + COLON + port + "/" + params.dbName());
            config.setUsername(params.dbUser());
            config.setPassword(params.dbPassword());
        } else {
            throw new SQLException("Unknown dbType: " + params.dbType());
        } */
        return new HikariDataSource(config);
    }

}
