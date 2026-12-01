/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package simplifiles;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal stand-in for the org.simplifiles.SimpliFiles helper used by the
 * export screen: enumerate the files of a directory and delete a directory
 * recursively.
 */
public final class SimpliFiles {

    private SimpliFiles() {
    }

    public static Directory directory(File file) {
        return new Directory(file);
    }

    public static final class Directory {
        private final File file;

        private Directory(File file) {
            this.file = file;
        }

        public List<File> walkFiles() {
            List<File> result = new ArrayList<>();
            collect(file, result);
            return result;
        }

        public void deleteRecursively() {
            delete(file);
        }

        private static void collect(File directory, List<File> out) {
            if (directory == null || !directory.exists()) {
                return;
            }
            File[] children = directory.listFiles();
            if (children == null) {
                return;
            }
            for (File child : children) {
                if (child.isDirectory()) {
                    collect(child, out);
                } else {
                    out.add(child);
                }
            }
        }

        private static void delete(File target) {
            if (target == null || !target.exists()) {
                return;
            }
            File[] children = target.listFiles();
            if (children != null) {
                for (File child : children) {
                    delete(child);
                }
            }
            //noinspection ResultOfMethodCallIgnored
            target.delete();
        }
    }
}
