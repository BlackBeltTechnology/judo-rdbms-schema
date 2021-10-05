package hu.blackbelt.judo.rdbms.schema.cli;

import com.lexicalscope.jewel.cli.Option;

@SuppressWarnings("checkstyle:methodcount")
public interface ExecuteParameters extends DatabaseParameters {

    @Option(longName = {"modelName", "JUDO_MODEL_NAME"}, shortName = "mn",
            description = "Model logical name. If it's not defined the base mode is used to determinate")
    String modelName();

    @Option(longName = {"baseModelVersion", "JUDO_BASE_MODEL_VERSION"}, shortName = "bv",
            defaultToNull = true,
            description = "Model base version. This the version incremental version updated from.")
    String baseModelVersion();

    @Option(longName = {"updateModelVersion", "JUDO_UPDATE_MODEL_VERSION"}, shortName = "uv",
            description = "Model update version. This the version incremental version updated to")
    String updateModelVersion();

    @Option(longName = {"incrementalDirectory", "JUDO_INCREMENTAL_MODEL_DIRECTORY"}, shortName = "id",
            defaultToNull = true,
            description = "When its defined the given directory used for resolve. By default the classpath")
    String incrementalDirectory();

    @Option(helpRequest = true)
    boolean getHelp();

}
