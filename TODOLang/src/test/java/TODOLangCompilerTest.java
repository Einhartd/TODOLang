import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import java.io.*;
import java.nio.file.*;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

public class TODOLangCompilerTest {
    
    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;

    @BeforeEach
    public void setUpStreams() {
        System.setOut(new PrintStream(outContent));
        LLVMGenerator.reset();  // Reset LLVM Generator state before each test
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
    
    private String readSourceFromFile(String filePath) throws IOException {
        return Files.readString(Paths.get(filePath));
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
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testAssign() throws Exception {
        String source = "TODOint x; x = 20; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("20", output, "Program should print 20");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testReadValue() throws Exception {
        String source = "TODOint x; TODOread x; TODOprint x;";
        String llvmIR = compile(source);
        
        // Print LLVM IR for debugging
        System.err.println("LLVM IR contents:\n" + llvmIR);
        
        // Create a temporary file with test input
        Path tempDir = Files.createTempDirectory("test");
        Path irFile = tempDir.resolve("test.ll");
        Path inputFile = tempDir.resolve("input.txt");

        String input = "42\n";

        // Write input data
        Files.write(inputFile, input.getBytes());
        
        // Write LLVM IR
        Files.write(irFile, llvmIR.getBytes());
        
        // Run with input redirection
        ProcessBuilder pb = new ProcessBuilder("lli", irFile.toString());
        pb.redirectInput(inputFile.toFile());
        Process process = pb.start();
        
        // Capture output
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String output = reader.readLine();
        
        // Wait for process to complete
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()));
            String error = errorReader.lines().collect(Collectors.joining("\n"));
            throw new RuntimeException("lli failed with exit code " + exitCode + ": " + error);
        }
        
        // Cleanup
        Files.deleteIfExists(irFile);
        Files.deleteIfExists(inputFile);
        Files.deleteIfExists(tempDir);
        
        assertEquals("42", output, "Program should read and print 42");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testIntDeclarationAndAssign() throws Exception {
        String source = "TODOint x = 2; x = 2; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2", output, "Program should print 2");
        System.err.println("Program output: "+output+"\n\n");
    }

    @Test
    public void testDoubleDeclarationAndAssign() throws Exception {
        String source = "TODOdouble x = 7.0; x = 5.0; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("5.000000", output, "Program should print 5.000000");
        System.err.println("Program output: "+output+"\n\n");
    }

    @Test
    public void testBoolDeclarationAndAssign() throws Exception {
        String source = "TODObool x = false; x = true; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: "+output+"\n\n");
    }

    @Test
    public void testAdd() throws Exception {
        String source = "TODOint x; x = 1+2+3-4; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2", output, "Program should print 2");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testMultiply() throws Exception {
        String source = "TODOdouble x; x = 1.0*2.0/2.0; x= x*3.0; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3.000000", output, "Program should print 3.000000");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void unaryAddMult() throws Exception {
        String source = "TODOint x; TODOint y = -6; x = 3+y*y; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("39", output, "Program should print 39");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testCast() throws Exception {
        String source = "TODOint x; TODOdouble y = 3.14 x = (TODOint) y; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testBool() throws Exception {
        String source = "TODObool x = true; TODOint y = (TODOint)x; TODOprint y;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testBoolToDouble() throws Exception {
        String source = "TODObool x = false; TODOdouble y = (TODOdouble)x; TODOprint y;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("0.000000", output, "Program should print 0");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testBoolPrint() throws Exception {
        String source = "TODObool x = true; TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testGreaterThan() throws Exception {
        String source = "TODOint x = 3; TODOint y = 2; TODObool z = x > y; TODOprint z;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testGreaterEqual() throws Exception {
        String source = "TODOint x = 3; TODOint y = 3; TODObool z = x >= y; TODOprint z;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testLessThan() throws Exception {
        String source = "TODOint x = 2; TODOint y = 3; TODObool z = x < y; TODOprint z;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testLessEqual() throws Exception {
        String source = "TODOint x = 3; TODOint y = 3; TODObool z = x <= y; TODOprint z;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testEquals() throws Exception {
        String source = "TODOint x = 3; TODOint y = 3; TODObool z = x == y; TODOprint z;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testNotEquals() throws Exception {
        String source = "TODOint x = 3; TODOint y = 3; TODObool z = x != y; TODOprint z;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("0", output, "Program should print 0");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testIf() throws Exception {
        String source = "TODOint x = 3; TODOif (x == 3) { TODOprint x; }";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testNotIf() throws Exception {
        String source = "TODOint x = 3; TODOif (x < 3) { x = 5; } TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testElse() throws Exception {
        String source = "TODOint x = 3; TODOif (x < 3) { x = 5; } else { x = 2; } TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2", output, "Program should print 2");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void multipleIf() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);
        
        // Create test file with source code
        Path testFile = testDir.resolve("multipleIf.todo");
        
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("6", output, "Program should print 6");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void loopTest() throws Exception {
        String source = "TODOint x= 1; TODOloop(3) { x = x + 1; } TODOprint x;";
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("4", output, "Program should print 4");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void nestedLoopsTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        // Create test file with source code
        Path testFile = testDir.resolve("nestedLoops.todo");

        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("260", output, "Program should print 260");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void basicFunctionTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        // Create test file with source code
        Path testFile = testDir.resolve("mainFuncTest.todo");

        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void multipleFunctionTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        // Create test file with source code
        Path testFile = testDir.resolve("multipleFunc.todo");

        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("4.140000", output, "Program should print 4.140000");
        System.err.println("Program output: " + output + "\n\n");
    }

}
