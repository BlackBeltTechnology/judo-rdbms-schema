package hu.blackbelt.judo.rdbms.schema.modelstore;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Store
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

import org.osgi.framework.Version;

import java.util.ArrayList;
import java.util.List;

public class VersionFactory {
    public static Version createVersion(String value) {
        String[] parts = value.split("\\.");
        List<String> vp = new ArrayList<>();
        for (int i = 0; i < parts.length; i++) {
            try {
                int v = Integer.parseInt(parts[i]);
                vp.add(Integer.toString(v));
            } catch (NumberFormatException e) {
                if (parts[i].contains("-")) {
                    String[] parts2 = parts[i].split("-");
                    try {
                        int i2 = Integer.parseInt(parts2[0]);
                        vp.add(Integer.toString(i2));
                        String v2 = "";
                        for (int j = 1; j < parts2.length; j++) {
                            if (j != 1) {
                                v2 += "-";
                            }
                            v2 += parts2[j];
                        }
                        vp.add(v2);
                    } catch (NumberFormatException e2) {
                        vp.add(parts[i]);
                    }

                } else {
                    vp.add(parts[i]);
                }
            }
        }

        int major = 0;
        int minor = 0;
        int micro = 0;
        String qualifier = "";
        if (vp.size() > 0) {
            major = Integer.parseInt(vp.get(0));
        }
        if (vp.size() > 1) {
            try {
                minor = Integer.parseInt(vp.get(1));
            } catch (NumberFormatException e) {
                qualifier += vp.get(1);
            }
        }
        if (vp.size() > 2) {
            try {
                micro = Integer.parseInt(vp.get(2));
            } catch (NumberFormatException e) {
                qualifier += vp.get(2);
            }
        }
        if (vp.size() > 3) {
            qualifier += vp.get(3);
        }
        if (qualifier.trim().equals("")) {
            qualifier = null;
        }
        return new Version(major, minor, micro, qualifier);
     }
}
