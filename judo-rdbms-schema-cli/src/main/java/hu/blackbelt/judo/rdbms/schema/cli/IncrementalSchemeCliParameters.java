package hu.blackbelt.judo.rdbms.schema.cli;

import com.lexicalscope.jewel.cli.Option;

@SuppressWarnings("checkstyle:methodcount")
public interface IncrementalSchemeCliParameters {

    @Option(longName = {"modelName", "JUDO_MODEL_NAME"}, shortName = "mn",
            description = "Model logical name.")
    String modelName();

    @Option(longName = {"baseVersion", "JUDO_MODEL_BASE_VERSION"}, shortName = "bv",
            description = "Model base version. This the version incremental version updated from")
    String baseVersion();

    @Option(longName = {"updateVersion", "JUDO_MODEL_UPDATE_VERSION"}, shortName = "uv",
            description = "Model update version. This the version incremental version updated to")
    String updateVersion();

    @Option(longName = {"directory", "JUDO_MODEL_DIRECTORY"}, shortName = "d",
            defaultToNull = true,
            description = "When its defined the given directory used for resolve. By default the classpath")
    String directory();


    @Option(longName = {"dbType", "JUDO_DB_TYPE"}, shortName = "t",
            description = "DataBase type. Possible valies: [ hsqldb | postgresql ]")
    String dbType();

    @Option(longName = {"dbName", "JUDO_DB_NAME"}, shortName = "n",
            description = "Defines the name of data source within application. The data source dependent services will use this name to referene.")
    String dbName();

    @Option(longName = {"dbUser", "JUDO_DB_USER"}, shortName = "u",
            defaultToNull = true,
            description = "Defines the user name of database used to connect.")
    String dbUser();

    @Option(longName = {"dbPassword", "JUDO_DB_PASSWORD"}, shortName = "p",
            defaultToNull = true,
            description = "Defines the password of datavase used to connect.")
    String dbPassword();

    @Option(longName = {"dbHost", "JUDO_DB_HOST"}, shortName = "h",
            defaultToNull = true,
            description = "Defines the host of database used to connect. The default value is localhost")
    String dbHost();

    @Option(longName = {"dbPort", "JUDO_DB_PORT"}, shortName = "r",
            defaultToNull = true,
            description = "Defines the port of database used to connect. the default value is depends on dbType variable. "
                    + "The dfault value is the vendor's default port. \n\t\tPostgresql: 5432\n\t\tHsqldb: 9001")
    String dbPort();

    @Option(helpRequest = true)
    boolean getHelp();
}
