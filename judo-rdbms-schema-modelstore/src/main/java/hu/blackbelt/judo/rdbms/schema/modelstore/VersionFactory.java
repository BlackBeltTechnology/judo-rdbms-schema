package hu.blackbelt.judo.rdbms.schema.modelstore;

import com.vdurmont.semver4j.Semver;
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
