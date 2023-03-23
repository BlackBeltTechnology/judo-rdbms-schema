---
-- #%L
-- Judo :: RDBMS :: Schema :: Maven :: CLI
-- %%
-- Copyright (C) 2018 - 2023 BlackBelt Technology
-- %%
-- This program and the accompanying materials are made available under the
-- terms of the Eclipse Public License 2.0 which is available at
-- http://www.eclipse.org/legal/epl-2.0.
-- 
-- This Source Code may also be made available under the following Secondary
-- Licenses when the conditions for such availability set forth in the Eclipse
-- Public License, v. 2.0 are satisfied: GNU General Public License, version 2
-- with the GNU Classpath Exception which is
-- available at https://www.gnu.org/software/classpath/license.html.
-- 
-- SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
-- #L%
---
-- Sql script not found for changed type of field [C_NON_MANDATORY] of [T_TESTUPDATEACTION_CONTRACT]

update T_TESTUPDATEACTION_CONTRACT set C_NON_MANDATORY =
(SELECT CAST (BACKUP_T_TESTUPDATEACTION_CONTRACT.C_NON_MANDATORY AS INTEGER)
  FROM BACKUP_T_TESTUPDATEACTION_CONTRACT
  WHERE BACKUP_T_TESTUPDATEACTION_CONTRACT.id = T_TESTUPDATEACTION_CONTRACT.id);
