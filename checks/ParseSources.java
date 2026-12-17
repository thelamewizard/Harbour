import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.io.File;
import java.util.List;

/** Parse without resolving Android SDK symbols. This does not build the APK. */
class ParseSources {
    public static void main(String[] files) throws Exception {
        JavaCompiler c = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var fm = c.getStandardFileManager(diagnostics, null, null)) {
            JavacTask task = (JavacTask) c.getTask(null, fm, diagnostics, List.of("-source", "17", "-Xlint:-options"),
                    null, fm.getJavaFileObjects(files));
            task.parse();
            diagnostics.getDiagnostics().forEach(System.err::println);
            if (!diagnostics.getDiagnostics().isEmpty()) throw new IllegalStateException("Parser error");
            System.out.println(files.length + " Java sources parsed");
        }
    }
}
