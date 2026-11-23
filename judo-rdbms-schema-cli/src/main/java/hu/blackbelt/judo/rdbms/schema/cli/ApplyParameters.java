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

import java.io.File;

import com.lexicalscope.jewel.cli.Option;

@SuppressWarnings("checkstyle:methodcount")
public interface ApplyParameters extends DatabaseParameters {

    @Option(longName = {"modelName", "JUDO_MODEL_NAME"}, shortName = "mn",
            description = "Model logical name. If it's not defined the base mode is used to determinate")
    String modelName();

    @Option(longName = {"updateModel", "JUDO_UPDATE_MODEL"}, shortName = "um",
            description = "Model update. This the version incremental version updated to")
    String updateModel();

    @Option(longName = {"outputDirectory", "JUDO_MODEL_OUTPUT_DIRECTORY"}, shortName = "od",
            description = "The given directory used to store the generated scripts. If direcotry exists the " +
                          "review is readed from it, when 'reviewScriptDirectory' is not defined.")
    File outputDirectory();

    @Option(longName = {"reviewScriptDirectory", "JUDO_MODEL_REVIEW_SCRIPT_DIRECTORY"}, shortName = "rsd",
            description = "The given directory used to load review scripts.", defaultToNull = true)
    File reviewScriptDirectory();

    @Option(longName = {"useXmiId", "JUDO_USE_XMI"}, shortName = "xmi",
            description = "Use the model XMI id as UUID in RDBMS model. It is help to prevent drop/create situation in rename.", defaultValue = "true")
    boolean useXmiId();

    @Option(longName = {"ignoreReview", "JUDO_IGNORE_REVIEW"}, shortName = "ir",
            description = "Accept changes which can cause data problems", defaultValue = "false")
    boolean ignoreReview();

    @Option(longName = {"transformationMode", "JUDO_TRANSFORMATION_MODE"}, shortName = "tm",
            description = "Liquibase generation engine: ZETA (Java, default) or ETL (needs the optional " +
                    "hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl add-on on the classpath).", defaultValue = "ZETA")
    String transformationMode();

    @Option(helpRequest = true)
    boolean getHelp();
}
