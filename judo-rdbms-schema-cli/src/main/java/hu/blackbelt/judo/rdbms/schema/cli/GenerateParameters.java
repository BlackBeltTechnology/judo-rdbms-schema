package hu.blackbelt.judo.rdbms.schema.cli;

import com.lexicalscope.jewel.cli.Option;

import java.io.File;

@SuppressWarnings("checkstyle:methodcount")
public interface GenerateParameters extends DatabaseParameters {

    @Option(longName = {"modelName", "JUDO_MODEL_NAME"}, shortName = "mn",
            description = "Model logical name.")
    String modelName();

    @Option(longName = {"baseModelFile", "JUDO_BASE_MODEL_FILE"}, shortName = "bm",
            defaultToNull = true,
            description = "Model base file. This the version incremental version generated from. " +
                    "If not defined, the latest model is used in the given database. In that case database options can be defined.")
    File baseModelFile();

    @Option(longName = {"baseModelVersion", "JUDO_BASE_MODEL_VERSION"}, shortName = "bv",
            defaultToNull = true,
            description = "Base model version. This the version incremental version updated from, it it is given overrides" +
                    "the version presented inside the base model")
    String baseModelVersion();

    @Option(longName = {"updateModelFile", "JUDO_UPDATE_MODEL_FILE"}, shortName = "uf",
            description = "Model update file. This the version incremental version updated to")
    File updateModelFile();

    @Option(longName = {"updateModelVersion", "JUDO_UPDATE_MODEL_VERSION"}, shortName = "uv",
            defaultToNull = true,
            description = "Model update version. This the version incremental version updated to, it it is given overrides" +
                    "the version presented inside the update model")
    String updateModelVersion();

    @Option(longName = {"outputDirectory", "JUDO_MODEL_OUTPUT_DIRECTORY"}, shortName = "od",
            description = "The given directory used to store the generated scripts. If direcotry exists the " +
            "review is readed from it, when 'reviewScriptDirectory' is not defined.")
    File outputDirectory();

    @Option(longName = {"reviewScriptDirectory", "JUDO_MODEL_REVIEW_SCRIPT_DIRECTORY"}, shortName = "rsd",
            description = "The given directory used to load review scripts.")
    File reviewScriptDirectory();

    @Option(helpRequest = true)
    boolean getHelp();
}
