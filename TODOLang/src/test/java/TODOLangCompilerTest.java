import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import java.io.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

public class TODOLangCompilerTest {
    
    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;

    @BeforeEach
    public void setUpStreams() {
        System.setOut(new PrintStream(outContent));
    }

    @AfterEach
    public void restoreStreams() {
        System.setOut(originalOut);
    }
    
    private String compile(String sourceCode) {
        // Create a lexer that feeds off of input CharStream
        TODOLangLexer lexer = new TODOLangLexer(CharStreams.fromString(sourceCode));
        
        // Create a buffer of tokens pulled from the lexer
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        
        // Create a parser that feeds off the tokens buffer
        TODOLangParser parser = new TODOLangParser(tokens);
        
        // Begin parsing at program rule
        TODOLangParser.ProgramContext tree = parser.program();

        ParseTreeWalker walker = new ParseTreeWalker();
        walker.walk(new LLVMActions(), tree);

        return LLVMGenerator.generate();
    }

    private String runLLVM(String llvmIR) throws Exception {
        // Write IR to temporary file
        Path irFile = Files.createTempFile("test", ".ll");
        Files.write(irFile, llvmIR.getBytes());
        
        System.err.println("LLVM IR written to: " + irFile);
        System.err.println("LLVM IR contents:\n" + llvmIR);

        // Convert to bitcode and run
        ProcessBuilder asPb = new ProcessBuilder("llvm-as", irFile.toString());
        Process asProcess = asPb.start();
        
        // Capture error output from llvm-as
        BufferedReader asError = new BufferedReader(new InputStreamReader(asProcess.getErrorStream()));
        String asErrorOutput = asError.lines().reduce("", (a, b) -> a + "\n" + b);
        
        int asExitCode = asProcess.waitFor();
        if (asExitCode != 0) {
            throw new RuntimeException("llvm-as failed with exit code " + asExitCode + ": " + asErrorOutput);
        }

        ProcessBuilder runPb = new ProcessBuilder("lli", irFile.toString());
        Process runProcess = runPb.start();
        
        // Capture the output
        BufferedReader reader = new BufferedReader(new InputStreamReader(runProcess.getInputStream()));
        StringBuilder output = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            output.append(line).append("\n");
        }
        
        // Capture error output from lli
        BufferedReader lliError = new BufferedReader(new InputStreamReader(runProcess.getErrorStream()));
        String lliErrorOutput = lliError.lines().reduce("", (a, b) -> a + "\n" + b);
        
        int runExitCode = runProcess.waitFor();
        if (runExitCode != 0) {
            throw new RuntimeException("lli failed with exit code " + runExitCode + ": " + lliErrorOutput);
        }
        
        // Cleanup
        try {
            Files.deleteIfExists(irFile);
        } catch (IOException e) {
            System.err.println("Warning: Could not delete temporary file: " + irFile);
        }
        
        return output.toString().trim();
    }

    @Test
    public void testPrintValue() throws Exception {
        String source = "TODOint x = 5; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("5", output, "Program should print 5");
        System.err.println("Program output: " + output);
    }

    @Test
    public void testAssign() throws Exception {
        String source = "TODOint x; x = 20; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("20", output, "Program should print 20");
        System.err.println("Program output: " + output);
    }

}
