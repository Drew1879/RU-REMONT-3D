import javax.tools.ToolProvider;
import java.util.*;
import java.nio.file.*;
class Compile {
 public static void main(String[] args) throws Exception {
  var compiler=ToolProvider.getSystemJavaCompiler();
  if(compiler==null)throw new IllegalStateException("JDK compiler not available");
  int status=compiler.run(null,System.out,System.err,args);
  if(status!=0)System.exit(status);
 }
}
