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

        tokens.fill();
        for (Token t : tokens.getTokens()) {
            System.err.printf("TOKEN: %-15s (%-20s)%n",
                    t.getText(),
                    new TODOLangParser(tokens).getVocabulary().getSymbolicName(t.getType())
            );
        }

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
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testPrint.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("5", output, "Program should print 5");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testAssign() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testAssign.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("20", output, "Program should print 20");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void testReadValue() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testReadValue.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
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
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testIntDeclareAssign.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2", output, "Program should print 2");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testDoubleDeclarationAndAssign() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testDoubleDeclareAssign.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("5.000000", output, "Program should print 5.0");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testBoolDeclarationAndAssign() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testBoolDeclareAssign.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testAdd() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testAdd.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2", output, "Program should print 2");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testMultiply() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testMultiply.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3.000000", output, "Program should print 3.000000");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void unaryAddMult() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testUnaryAddMult.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("39", output, "Program should print 39");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testCast() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testCast.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testBool() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testBool.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testBoolToDouble() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testBoolToDouble.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("0.000000", output, "Program should print 0.000000");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testBoolPrint() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testBoolPrint.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testGreaterThan() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testGreaterThan.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testGreaterEqual() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testGreaterEqual.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testLessThan() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testLessThan.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testLessEqual() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testLessEqual.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testEquals() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testEquals.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1", output, "Program should print 1");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testNotEquals() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testNotEquals.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("0", output, "Program should print 0");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testIf() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testIf.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testNotIf() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testNotIf.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void testElse() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testElse.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2", output, "Program should print 2");
        System.err.println("Program output: " + output+"\n\n");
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
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("testLoop.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("4", output, "Program should print 4");
        System.err.println("Program output: " + output+"\n\n");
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

    @Test
    public void globalVariableTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("globalVarTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2.000000", output, "Program should print 2.000000");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void localVariableTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("localVarTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void multipleScopeTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("multipleScopeTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("10", output, "Program should print 10");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void functionScopeTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("functionScopeTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("5.140000", output, "Program should print 5.140000");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void booleanAndTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("booleanAndTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("0", output, "Program should print 0");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void booleanOrTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("booleanOrTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("0", output, "Program should print 0");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void booleanXorTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("booleanXorTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("0", output, "Program should print 0");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void arrayBasicTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("arrayTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void arrayAssignmentTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("arrayAssignmentTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("4", output, "Program should print 4");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void arrayToArrayAssignmentTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("arrayToArrayAssignmentTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("2", output, "Program should print 2");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void arrayPrintTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("arrayPrintTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1\n2", output, "Program should print 1 2 ");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void arrayReadTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("arrayReadTest.todo");

        // Read source from file
        String source = readSourceFromFile(testFile.toString());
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
    public void stringDeclarationAndPrintTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("stringDeclarationAndPrintTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("Hello World!", output, "Program should print \"Hello World!\"");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void stringDeclarationTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("stringDeclarationTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("Hi there!", output, "Program should print \"Hi there!\"");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void stringAssignmentTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("stringAssignmentTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("test", output, "Program should print \"test\"");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void stringReadTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("stringReadTest.todo");

        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);

        // Print LLVM IR for debugging
        System.err.println("LLVM IR contents:\n" + llvmIR);

        // Create a temporary file with test input
        Path tempDir = Files.createTempDirectory("test");
        Path irFile = tempDir.resolve("test.ll");
        Path inputFile = tempDir.resolve("input.txt");

        String input = "test123!\n";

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

        assertEquals("test123!", output, "Program should read and print test123!");
        System.err.println("Program output: " + output+"\n\n");
    }


    @Test
    public void RozszerzeniePrecyzji() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("RozszerzeniePrecyzji.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("4.000000", output, "Program should print 4.000000");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void float32CastTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("float32CastTest.todo");
        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("5.000000", output, "Program should print 5.000000");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void float32ReadTest() throws Exception {
        // Create test file directory if it doesn't exist
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);

        Path testFile = testDir.resolve("float32ReadTest.todo");

        // Read source from file
        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);

        // Print LLVM IR for debugging
        System.err.println("LLVM IR contents:\n" + llvmIR);

        // Create a temporary file with test input
        Path tempDir = Files.createTempDirectory("test");
        Path irFile = tempDir.resolve("test.ll");
        Path inputFile = tempDir.resolve("input.txt");

        String input = "10.0f\n";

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

        assertEquals("10.000000", output, "Program should read and print 10.000000");
        System.err.println("Program output: " + output+"\n\n");
    }

    @Test
    public void structBasicAssignmentTest() throws Exception {
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);
        Path testFile = testDir.resolve("structBasicAssignmentTest.todo");

        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("15", output, "Program should print 15");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void structMultipleFieldsTest() throws Exception {
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);
        Path testFile = testDir.resolve("structMultipleFieldsTest.todo");

        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("3", output, "Program should print 3");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void structFieldOverrideTest() throws Exception {
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);
        Path testFile = testDir.resolve("structFieldOverrideTest.todo");

        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("7", output, "Program should print 7");
        System.err.println("Program output: " + output + "\n\n");
    }

    @Test
    public void structPrintFieldsTest() throws Exception {
        Path testDir = Paths.get("src/test/resources");
        Files.createDirectories(testDir);
        Path testFile = testDir.resolve("structPrintFieldsTest.todo");

        String source = readSourceFromFile(testFile.toString());
        String llvmIR = compile(source);
        String output = runLLVM(llvmIR);
        assertEquals("1020", output.replaceAll("[^0-9]", ""), "Program should print 10 and 20");
        System.err.println("Program output: " + output + "\n\n");
    }

//    @Test
//    public void classMethodTest() throws Exception {
//        Path testDir = Paths.get("src/test/resources");
//        Files.createDirectories(testDir);
//
//        Path testFile = testDir.resolve("classMethodTest.todo");
//        String source = readSourceFromFile(testFile.toString());
//        String llvmIR = compile(source);
//        String output = runLLVM(llvmIR);
//
//        assertEquals("6", output.replaceAll("[^0-9]", ""), "Program powinien wypisać 6");
//        System.err.println("Program output: " + output + "\n\n");
//    }

}
