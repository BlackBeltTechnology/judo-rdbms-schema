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

    @Option(longName = {"useXmiId", "JUDO_USE_XMI"}, shortName = "xmi",
            description = "Use the model XMI id as a UUID in the RDBMS model. This helps to prevent drop/create situations after rename.", defaultValue = "true")
    boolean useXmiId();

    @Option(longName = {"transformationMode", "JUDO_TRANSFORMATION_MODE"}, shortName = "tm",
            description = "Liquibase generation engine: ZETA (Java, default) or ETL (needs the optional " +
                    "hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl add-on on the classpath).", defaultValue = "ZETA")
    String transformationMode();

    @Option(helpRequest = true)
    boolean getHelp();
}
