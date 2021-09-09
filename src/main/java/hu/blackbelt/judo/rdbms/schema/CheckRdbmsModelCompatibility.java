package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.rdbms.*;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.sql.SQLException;

import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsIncremental.transformRdbmsIncrementalModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.buildRdbmsModel;
import static hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport.rdbmsModelResourceSupportBuilder;

@Slf4j
public class CheckRdbmsModelCompatibility {
    private CheckRdbmsModelCompatibility() {
    }

    private static RdbmsModelResourceSupport getIncremental(RdbmsModel current, RdbmsModel candidate, String dialect) throws SQLException {
            RdbmsModel incrementalRdbmsModel = buildRdbmsModel().name("Incremental").build();

            try {
                transformRdbmsIncrementalModel(current, candidate, incrementalRdbmsModel, dialect, false);
            } catch (IOException e) {
                throw new IllegalStateException("Could not load RDBMS model", e);
            } catch (RdbmsModel.RdbmsValidationException e) {
                throw new IllegalStateException("Invalid RDBMS model", e);
            } catch (Exception e) {
                throw new IllegalStateException("Error on execution", e);
            }

            RdbmsModelResourceSupport incremental = rdbmsModelResourceSupportBuilder()
                    .resourceSet(incrementalRdbmsModel.getResourceSet())
                    .uri(org.eclipse.emf.common.util.URI.createURI("rdbms-incremental"))
                    .build();

            return incremental;
    }

    private static void printReport(RdbmsOperationMeta rdbmsOperation, StringBuilder sb) {
        if (rdbmsOperation.getIncrementalModel().getTableOperations().size() > 0) {
            sb.append("DATABASE HAVE TO BE UPDATED!\n\n");
            for (RdbmsTableOperation operation : rdbmsOperation.getIncrementalModel().getTableOperations()) {
                if (operation instanceof RdbmsCreateTableOperation) {
                    RdbmsCreateTableOperation rdbmsCreateTableOperation = (RdbmsCreateTableOperation) operation;
                    sb.append("\nCreate table operation: " +
                            rdbmsCreateTableOperation.getTable().getName() + " - " +
                            rdbmsCreateTableOperation.getTable().getSqlName());
                } else if (operation instanceof RdbmsDeleteFieldOperation) {
                    RdbmsDeleteTableOperation rdbmsDeleteTableOperation = (RdbmsDeleteTableOperation) operation;
                    sb.append("\nDelete table operation: " +
                            rdbmsDeleteTableOperation.getTable().getName() + " - " +
                            rdbmsDeleteTableOperation.getTable().getSqlName());
                } else if (operation instanceof RdbmsModifyTableOperation) {
                    RdbmsModifyTableOperation rdbmsModifyTableOperation = (RdbmsModifyTableOperation) operation;
                    sb.append("\nModifiy table operation: " +
                            rdbmsModifyTableOperation.getTable().getName() + " - " +
                            rdbmsModifyTableOperation.getTable().getSqlName() +
                            "\n\tName changed: " + rdbmsModifyTableOperation.isNameChanged());
                    for (RdbmsCreateFieldOperation createFieldOperation : rdbmsModifyTableOperation.getCreateFieldOperations()) {
                        sb.append("\n\tCreate field: " + createFieldOperation.getField().getName() + " - " +
                                createFieldOperation.getField().getSqlName());
                    }
                    for (RdbmsDeleteFieldOperation deleteFieldOperation : rdbmsModifyTableOperation.getDeleteFieldOperations()) {
                        sb.append("\n\tDelete field: " + deleteFieldOperation.getField().getName() + " - " +
                                deleteFieldOperation.getField().getSqlName());
                    }
                    for (RdbmsModifyFieldOperation modifyFieldOperation : rdbmsModifyTableOperation.getModifyFieldOperations()) {
                        sb.append("\n\tModify field: " + modifyFieldOperation.getField().getName() + " - " +
                                modifyFieldOperation.getField().getSqlName() +
                                "\n\t\tName changed:      " + modifyFieldOperation.isNameChanged() +
                                "\n\t\tSize changed:      " + modifyFieldOperation.isSizeChanged() +
                                "\n\t\tType changed:      " + modifyFieldOperation.isTypeChanged() +
                                "\n\t\tMandatory changed: " + modifyFieldOperation.isMandatoryChanged()
                        );
                    }
                }
            }
            sb.append("\n\n");
        }
    }

    public static boolean isRdbmsModelIdentical(RdbmsModel current, RdbmsModel candidate, String dialect, StringBuilder reportBuilder) throws SQLException {

        RdbmsModelResourceSupport incremental = getIncremental(current, candidate, dialect);

        // Make diff and check there is any change in model. It there is have to stop the run.
        RdbmsOperationMeta rdbmsOperation = incremental.getStreamOfRdbmsRdbmsOperationMeta()
                .findFirst().orElseThrow(() -> new IllegalStateException("Could not get RDBM Operation meta"));

        StringBuilder sb = reportBuilder;
        if (sb == null) {
            sb = new StringBuilder();
        }
        printReport(rdbmsOperation, sb);
        if (reportBuilder == null && sb.toString().length() > 0) {
            log.error(sb.toString());
        }
        return rdbmsOperation.getIncrementalModel().getTableOperations().size() == 0;
    }

    public static boolean isRdbmsModelAutoApplyable(RdbmsModel current, RdbmsModel candidate, String dialect, StringBuilder reportBuilder) throws SQLException {
        RdbmsModelResourceSupport incremental = getIncremental(current, candidate, dialect);

        // Make diff and check there is any change in model. It there is have to stop the run.
        RdbmsOperationMeta rdbmsOperation = incremental.getStreamOfRdbmsRdbmsOperationMeta()
                .findFirst().orElseThrow(() -> new IllegalStateException("Could not get RDBM Operation meta"));

        StringBuilder sb = reportBuilder;
        if (sb == null) {
            sb = new StringBuilder();
        }
        printReport(rdbmsOperation, sb);
        if (reportBuilder == null && sb.toString().length() > 0) {
            log.error(sb.toString());
        }
        return rdbmsOperation.getIncrementalModel().getTableOperations().size() == 0;
    }


    public static boolean isRdbmsModelCompatible(RdbmsModel current, RdbmsModel candidate, String dialect) throws SQLException {
        RdbmsModel incrementalRdbmsModel = buildRdbmsModel().name("Incremental").build();

        try {
            transformRdbmsIncrementalModel(current, candidate, incrementalRdbmsModel, dialect, false);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load RDBMS model", e);
        } catch (RdbmsModel.RdbmsValidationException e) {
            throw new IllegalStateException("Invalid RDBMS model", e);
        } catch (Exception e) {
            throw new IllegalStateException("Error on execution", e);
        }

        RdbmsModelResourceSupport incremental = rdbmsModelResourceSupportBuilder()
                .resourceSet(incrementalRdbmsModel.getResourceSet())
                .uri(org.eclipse.emf.common.util.URI.createURI("rdbms-incremental"))
                .build();

        // Make diff and check there is any change in model. It there is have to stop the run.
        RdbmsOperationMeta rdbmsOperation = incremental.getStreamOfRdbmsRdbmsOperationMeta()
                .findFirst().orElseThrow(() -> new IllegalStateException("Could not get RDBM Operation meta"));

        StringBuilder sb = new StringBuilder();
        if (rdbmsOperation.getIncrementalModel().getTableOperations().size() > 0) {
            sb.append("DATABASE HAVE TO BE UPDATED!\n\n");
            for (RdbmsTableOperation operation : rdbmsOperation.getIncrementalModel().getTableOperations()) {
                if (operation instanceof RdbmsCreateTableOperation) {
                    RdbmsCreateTableOperation rdbmsCreateTableOperation = (RdbmsCreateTableOperation) operation;
                    sb.append("\nCreate table operation: " +
                            rdbmsCreateTableOperation.getTable().getName() + " - " +
                            rdbmsCreateTableOperation.getTable().getSqlName());
                } else if (operation instanceof RdbmsDeleteFieldOperation) {
                    RdbmsDeleteTableOperation rdbmsDeleteTableOperation = (RdbmsDeleteTableOperation) operation;
                    sb.append("\nDelete table operation: " +
                            rdbmsDeleteTableOperation.getTable().getName() + " - " +
                            rdbmsDeleteTableOperation.getTable().getSqlName());
                } else if (operation instanceof RdbmsModifyTableOperation) {
                    RdbmsModifyTableOperation rdbmsModifyTableOperation = (RdbmsModifyTableOperation) operation;
                    sb.append("\nModifiy table operation: " +
                            rdbmsModifyTableOperation.getTable().getName() + " - " +
                            rdbmsModifyTableOperation.getTable().getSqlName() +
                            "\n\tName changed: " + rdbmsModifyTableOperation.isNameChanged());
                    for (RdbmsCreateFieldOperation createFieldOperation : rdbmsModifyTableOperation.getCreateFieldOperations()) {
                        sb.append("\n\tCreate field: " + createFieldOperation.getField().getName() + " - " +
                                createFieldOperation.getField().getSqlName());
                    }
                    for (RdbmsDeleteFieldOperation deleteFieldOperation : rdbmsModifyTableOperation.getDeleteFieldOperations()) {
                        sb.append("\n\tDelete field: " + deleteFieldOperation.getField().getName() + " - " +
                                deleteFieldOperation.getField().getSqlName());
                    }
                    for (RdbmsModifyFieldOperation modifyFieldOperation : rdbmsModifyTableOperation.getModifyFieldOperations()) {
                        sb.append("\n\tModify field: " + modifyFieldOperation.getField().getName() + " - " +
                                modifyFieldOperation.getField().getSqlName() +
                                "\n\t\tName changed:      " + modifyFieldOperation.isNameChanged() +
                                "\n\t\tSize changed:      " + modifyFieldOperation.isSizeChanged() +
                                "\n\t\tType changed:      " + modifyFieldOperation.isTypeChanged() +
                                "\n\t\tMandatory changed: " + modifyFieldOperation.isMandatoryChanged()
                        );
                    }
                }
            }
            sb.append("\n\n");
            log.error(sb.toString());
        }

        return rdbmsOperation.getIncrementalModel().getTableOperations().size() == 0;
    }
}
