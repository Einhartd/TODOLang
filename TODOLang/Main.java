import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

public class Main {
  public static void main(String[] args) throws Exception {
    //Read input from file
    CharStream input = CharStreams.fromFileName(args[0]);
    //Create lexer
    TODOLangLexer lexer = new TODOLangLexer(input);
    // Create token stream
    CommonTokenStream tokens = new CommonTokenStream(lexer);
    //Create parser
    TODOLangParser parser = new TODOLangParser(tokens);
    //Parse the input
    ParseTree tree = parser.prog();
    // Create walker and listener (need to create LLVMActions and LLVMGenerator)
    ParseTreeWalker walker = new ParseTreeWalker();
    walker.walk(new LLVMActions(), tree);
  }
}
