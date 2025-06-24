import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

/**
 * Breaker class used for managing control flow labels in conditionals and loops.
 * Each breaker represents a control flow construct with a unique label and counter
 * indicating how many sections (labels) are still needed for that construct.
 */
class Breaker {
    String label;    // Unique identifier for the control flow construct
    int counter;     // Number of remaining sections for this construct

    Breaker(String label, int counter) {
        this.label = label;
        this.counter = counter;
    }
}

/**
 * LLVM IR Code Generator for TODOLang
 * <p>
 * This class generates LLVM Intermediate Representation (IR) code from TODOLang constructs.
 * It provides static methods to emit various LLVM instructions including:
 * - Variable declarations and operations
 * - Function definitions and calls
 * - Control flow (conditionals, loops)
 * - Arithmetic and logical operations
 * - Type conversions and comparisons
 * - Input/output operations
 */
class LLVMGenerator {

    // Code generation buffers
    static String header_text = "";    // Global declarations and constants
    static String main_text = "";      // Main code body

    // Register counters for generating unique LLVM register names
    static int reg = 1;               // Main register counter
    static int header_reg = 1;        // Header register counter for string literals

    // Control flow management
    static int br = 0;                        // Branch label counter
    static Stack<Breaker> breakers = new Stack<>();  // Stack for nested control structures

    /*
     * ============================================================================
     * UTILITY METHODS
     * ============================================================================
     */

    /**
     * Maps TODOLang types to corresponding LLVM IR types.
     * Centralizes type mapping to ensure consistency across all methods.
     */
    static String getLLVMType(VarType type) {
        return switch (type) {
            case INT -> "i32";
            case DOUBLE -> "double";
            case BOOL -> "i1";
            case FLOAT32 -> "float";
            case VOID -> "void";
            default -> throw new IllegalArgumentException("Unknown type: " + type);
        };
    }

    /**
     * Formats a list of function arguments for LLVM IR.
     * Used by both function declarations and function calls.
     */
    static String formatArguments(List<Value> args) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < args.size(); i++) {
            String argType = getLLVMType(args.get(i).type);
            result.append(argType).append(" ").append(args.get(i).name);
            if (i != args.size() - 1) {
                result.append(", ");
            }
        }
        return result.toString();
    }

    /*
     * ============================================================================
     * FUNCTION DECLARATION AND MANAGEMENT
     * ============================================================================
     */

    /**
     * Generates LLVM function definition header with return type and name.
     */
    static void defineFunc(String id, VarType type) {
        String definedType = getLLVMType(type);
        main_text += "define " + definedType + " " + id;
    }

    /**
     * Adds function parameters to function definition.
     * Generates parameter list with types and names.
     */
    static void addFuncParams(List<Value> args) {
        main_text += "(" + formatArguments(args) + ") nounwind{\n";
    }

    /**
     * Ends function definition block.
     */
    static void endFunc() {
        main_text += "}\n";
    }

    /**
     * Generates return statement with typed value.
     */
    static void ret(VarType type, String id) {
        String retType = getLLVMType(type);
        main_text += "ret " + retType + " " + id + "\n";
    }

    /**
     * Generates void return statement.
     */
    static void retVoid() {
        main_text += "ret void\n";
    }

    /**
     * Generates function call instruction.
     * Handles both void and non-void functions, with or without arguments.
     */
    static void callFunction(VarType type, String id, List<Value> args) {
        String returnType = getLLVMType(type);

        if (args.isEmpty()) {
            main_text += "call " + returnType + " " + id + "()\n";
        } else {
            if (type == VarType.VOID) {
                main_text += "call " + returnType + " " + id + "(";
            } else {
                main_text += "%" + reg + " = call " + returnType + " " + id + "(";
            }
            main_text += formatArguments(args) + ")\n";
        }
        reg++;
    }

    /*
     * ============================================================================
     * VARIABLE DECLARATIONS AND MEMORY MANAGEMENT
     * ============================================================================
     */

    /**
     * Declares local variable by allocating stack space.
     */
    static void declareVariable(VarType type) {
        String llvmType = getLLVMType(type);
        main_text += "%" + reg + " = alloca " + llvmType + "\n";
        reg++;
    }

    /**
     * Declares global variable with initial value.
     */
    static void declareGlobalVariable(String id, VarType type, String value) {
        String llvmType = getLLVMType(type);
        main_text += id + " = global " + llvmType + " " + value + "\n";
    }

    /**
     * Declares global array variable with optional initialization.
     */
    static void declareGlobalArrayVariable(String id, VarType type, String size, ArrayList<String> values) {
        String llvmType = getLLVMType(type);

        ArrayList<String> typedValues = new ArrayList<>();
        for (String value : values) {
            typedValues.add(llvmType + " " + value);
        }

        String initializer;
        if (values.isEmpty()) {
            initializer = "zeroinitializer";
        } else {
            initializer = "[" + String.join(", ", typedValues) + "]";
        }

        main_text += id + " = global [" + size + " x " + llvmType + "] " + initializer + "\n";
    }

    /**
     * Declares local array variable by allocating stack space.
     */
    static void declareLocalArrayVariable(VarType type, String size) {
        String llvmType = getLLVMType(type);
        main_text += "%" + reg + " = alloca [" + size + " x " + llvmType + "]\n";
        reg++;
    }

    /**
     * Generates pointer to specific array element using getelementptr.
     */
    static void getPointerToArrayElement(String id, String size, String index, VarType type) {
        String valType = getLLVMType(type);
        main_text += "%" + reg + " = getelementptr [" + size + " x " + valType + "], ptr " + id + ", i32 0, i32 " + index + "\n";
        reg++;
    }

    /*
     * ============================================================================
     * STRING HANDLING
     * ============================================================================
     */

    /**
     * Declares string literal constant in header section.
     */
    static void declareStringLiteral(String value, int length) {
        length = length + 1;  // Add space for null terminator
        String lengthStr = String.valueOf(length);
        header_text += "@.str." + header_reg + " = private unnamed_addr constant [" + lengthStr + " x i8] c\"" + value + "\\00\"\n";
        header_reg++;
    }

    /**
     * Declares string buffer (256 bytes) for dynamic string operations.
     */
    static void declareString() {
        main_text += "%" + reg + " = alloca [256 x i8]\n";
        reg++;
    }

    /**
     * Initializes string buffer with literal value and fills remaining space with zeros.
     */
    static void initializeStringBuffer(String id, String literal, int length) {
        length++;
        // Get pointer to start of string literal
        main_text += "%" + reg + " = getelementptr inbounds [" + length + " x i8], ptr " + literal + ", i64 0, i64 0\n";
        int startLiteral = reg;
        reg++;

        // Copy string literal to buffer
        main_text += "call void @llvm.memcpy.p0.p0.i64(ptr " + id + ", ptr %" + startLiteral + ", i64 " + length + ", i1 false)\n";

        // Get pointer to end of copied string in buffer
        main_text += "%" + reg + " = getelementptr inbounds i8, ptr " + id + ", i64 " + length + "\n";
        int endBuffer = reg;
        reg++;

        // Calculate remaining buffer space
        main_text += "%" + reg + " = sub i64 256, " + length + "\n";
        int sub = reg;
        reg++;

        // Fill remaining buffer with zeros
        main_text += "call void @llvm.memset.p0.i64(ptr %" + endBuffer + ", i8 0, i64 %" + sub + ", i1 false)\n";
    }

    /**
     * Copies content from one string buffer to another.
     */
    static void copyStringBuffer(String fromString, String toString) {
        main_text += "call void @llvm.memcpy.p0.p0.i64(ptr " + toString + ", ptr " + fromString + ", i64 256, i1 false)\n";
    }

    /*
     * ============================================================================
     * VARIABLE OPERATIONS
     * ============================================================================
     */

    /**
     * Stores value into variable memory location.
     */
    static void assignVal(String id, String value, VarType type) {
        String valType = getLLVMType(type);
        main_text += "store " + valType + " " + value + ", ptr " + id + "\n";
    }

    /**
     * Loads value from variable memory location into register.
     */
    static void loadVariable(String id, VarType type) {
        String valType = type == VarType.STRING ? "ptr" : getLLVMType(type);
        main_text += "%" + reg + " = load " + valType + ", ptr " + id + "\n";
        reg++;
    }

    /*
     * ============================================================================
     * ARITHMETIC OPERATIONS
     * ============================================================================
     */

    /**
     * Generates addition operation for different numeric types.
     */
    static void addVal(String val1, String val2, VarType type) {
        String valType = getLLVMType(type);
        String operation = (type == VarType.INT) ? "add" : "fadd";
        main_text += "%" + reg + " = " + operation + " " + valType + " " + val1 + ", " + val2 + "\n";
        reg++;
    }

    /**
     * Generates subtraction operation for different numeric types.
     */
    static void subVal(String val1, String val2, VarType type) {
        String valType = getLLVMType(type);
        String operation = (type == VarType.INT) ? "sub" : "fsub";
        main_text += "%" + reg + " = " + operation + " " + valType + " " + val1 + ", " + val2 + "\n";
        reg++;
    }

    /**
     * Generates multiplication operation for different numeric types.
     */
    static void multVal(String val1, String val2, VarType type) {
        String valType = getLLVMType(type);
        String operation = (type == VarType.INT) ? "mul" : "fmul";
        main_text += "%" + reg + " = " + operation + " " + valType + " " + val1 + ", " + val2 + "\n";
        reg++;
    }

    /**
     * Generates division operation for different numeric types.
     */
    static void divVal(String val1, String val2, VarType type) {
        String valType = getLLVMType(type);
        String operation = switch (type) {
            case INT -> "sdiv";
            case DOUBLE, FLOAT32 -> "fdiv";
            default -> throw new IllegalArgumentException("Division not supported for type: " + type);
        };
        main_text += "%" + reg + " = " + operation + " " + valType + " " + val1 + ", " + val2 + "\n";
        reg++;
    }

    /**
     * Generates negation operation for numeric values.
     */
    static void negVal(String val, VarType type) {
        String operation = switch (type) {
            case INT -> "sub i32 0, ";
            case DOUBLE -> "fsub double 0.0, ";
            case FLOAT32 -> "fsub float 0.0, ";
            default -> throw new IllegalArgumentException("Negation not supported for type: " + type);
        };
        main_text += "%" + reg + " = " + operation + val + "\n";
        reg++;
    }

    /*
     * ============================================================================
     * TYPE CONVERSION OPERATIONS
     * ============================================================================
     */

    /**
     * Converts signed integer to double-precision floating-point.
     */
    static void sitofp(String id) {
        main_text += "%" + reg + " = sitofp i32 " + id + " to double\n";
        reg++;
    }

    /**
     * Converts double-precision floating-point to signed integer.
     */
    static void fptosi(String id) {
        main_text += "%" + reg + " = fptosi double " + id + " to i32\n";
        reg++;
    }

    /**
     * Zero-extends boolean (i1) to 32-bit integer.
     */
    static void zext_bool_to_int(String id) {
        main_text += "%" + reg + " = zext i1 " + id + " to i32\n";
        reg++;
    }

    /**
     * Zero-extends boolean to integer, then converts to double.
     */
    static void zext_bool_to_double(String id) {
        main_text += "%" + reg + " = zext i1 " + id + " to i32\n";
        String register = "%" + reg;
        reg++;
        sitofp(register);
    }

    /*
     * ============================================================================
     * COMPARISON OPERATIONS
     * ============================================================================
     */

    /**
     * Generates integer comparison operation.
     */
    static void cmpI32(String op, String val1, String val2) {
        String llvmOp = switch (op) {
            case "==" -> "eq";
            case "!=" -> "ne";
            case "<" -> "slt";
            case ">" -> "sgt";
            case "<=" -> "sle";
            case ">=" -> "sge";
            default -> throw new IllegalArgumentException("Unknown operator: " + op);
        };
        main_text += "%" + reg + " = icmp " + llvmOp + " i32 " + val1 + ", " + val2 + "\n";
        reg++;
    }

    /**
     * Generates floating-point comparison operation for any floating-point type.
     */
    static void cmpFloating(String type, String op, String val1, String val2) {
        String llvmOp = switch (op) {
            case "==" -> "oeq";
            case "!=" -> "one";
            case "<" -> "olt";
            case ">" -> "ogt";
            case "<=" -> "ole";
            case ">=" -> "oge";
            default -> throw new IllegalArgumentException("Unknown operator: " + op);
        };
        main_text += "%" + reg + " = fcmp " + llvmOp + " " + type + " " + val1 + ", " + val2 + "\n";
        reg++;
    }

    /**
     * Convenience method for double-precision floating-point comparison.
     */
    static void cmpDouble(String op, String val1, String val2) {
        cmpFloating("double", op, val1, val2);
    }

    /**
     * Convenience method for single-precision floating-point comparison.
     */
    static void cmpFloat(String op, String val1, String val2) {
        cmpFloating("float", op, val1, val2);
    }

    /*
     * ============================================================================
     * LOGICAL OPERATIONS
     * ============================================================================
     */

    /**
     * Generates boolean negation (logical NOT) operation.
     */
    static void not_bool(String val) {
        main_text += "%" + reg + " = xor i1 " + val + ", 1\n";
        reg++;
    }

    /**
     * Generates boolean operations (AND, OR, XOR).
     */
    static void booleanOperations(String op, String val1, String val2) {
        String llvmOp = switch (op) {
            case "&&" -> "and";
            case "||" -> "or";
            case "^" -> "xor";
            default -> throw new IllegalArgumentException("Unknown operator: " + op);
        };
        main_text += "%" + reg + " = " + llvmOp + " i1 " + val1 + ", " + val2 + "\n";
        reg++;
    }

    /*
     * ============================================================================
     * CONTROL FLOW OPERATIONS
     * ============================================================================
     */

    /**
     * Starts simple if statement without else clause.
     * Creates branch to true label or end label.
     */
    static void condStartIf(String id) {
        main_text += "br i1 " + id + ", label %true" + br + ", label %end" + br + "\n";
        breakers.push(new Breaker(String.valueOf(br), 3));  // 3 sections for simple if
        br++;
    }

    /**
     * Starts if-else statement.
     * Creates branch to true label or false label.
     */
    static void condStartIfElse(String id) {
        main_text += "br i1 " + id + ", label %true" + br + ", label %false" + br + "\n";
        breakers.push(new Breaker(String.valueOf(br), 5));  // 5 sections for if-else
        br++;
    }

    /**
     * Starts a labeled section in control flow.
     * Used for true/false/end labels in conditionals.
     */
    static void startSection(String text) {
        Breaker breaker = breakers.pop();
        main_text += text + breaker.label + ":\n";
        breaker.counter--;
        if (breaker.counter > 0) {
            breakers.push(breaker);
        }
    }

    /**
     * Initializes loop structure and creates loop condition label.
     */
    static void breakSectionLoop() {
        main_text += "br label %" + "loop_condition" + br + "\n";
        breakers.push(new Breaker(String.valueOf(br), 5));  // 5 sections for loop
        br++;
    }

    /**
     * Creates conditional branch for loop continuation.
     * Branches to loop body or loop exit based on condition.
     */
    static void condBreakLoop(String cmpReg) {
        Breaker breaker = breakers.pop();
        main_text += "br i1 " + cmpReg + ", label %loop_body" + breaker.label + ", label %loop_exit" + breaker.label + "\n";
        breaker.counter--;
        if (breaker.counter > 0) {
            breakers.push(breaker);
        }
    }

    /**
     * Creates unconditional branch to specified label.
     */
    static void breakSection(String text) {
        Breaker breaker = breakers.pop();
        main_text += "br label %" + text + breaker.label + "\n";
        breaker.counter--;
        breakers.push(breaker);
    }

    /*
     * ============================================================================
     * INPUT/OUTPUT OPERATIONS
     * ============================================================================
     */

    /**
     * Generates printf call for printing variables of different types.
     * Handles type-specific formatting and boolean conversion.
     */
    static void printfVal(String id, VarType type) {
        String valType;
        String strp;
        String loadedValueRegister;

        switch (type) {
            case INT:
                loadVariable(id, type);
                valType = "i32";
                strp = "@strpi";
                loadedValueRegister = "%" + (reg - 1);
                break;
            case DOUBLE:
                loadVariable(id, type);
                valType = "double";
                strp = "@strpd";
                loadedValueRegister = "%" + (reg - 1);
                break;
            case FLOAT32:
                loadVariable(id, type);
                valType = "float";
                strp = "@strpf";
                loadedValueRegister = "%" + (reg - 1);
                break;
            case BOOL:
                loadVariable(id, type);
                String boolRegister = "%" + (reg - 1);
                zext_bool_to_int(boolRegister);  // Convert boolean to integer for printing
                valType = "i32";
                strp = "@strpi";
                loadedValueRegister = "%" + (reg - 1);
                break;
            case STRING:
                valType = "ptr";
                strp = "@.strps";
                loadedValueRegister = id;
                break;
            default:
                System.err.println("Unsupported type for printing: " + type);
                return;
        }

        String formatArraySize = "4";
        main_text += "%" + reg + " = call i32 (ptr, ...) @printf(ptr getelementptr inbounds ([" + formatArraySize + " x i8], ptr " + strp + ", i32 0, i32 0), " + valType + " " + loadedValueRegister + ")\n";
        reg++;
    }

    /**
     * Generates scanf call for reading input into variables.
     * Handles different input formats based on variable type.
     */
    static void scanfVar(String id, VarType type) {
        String size;
        String str;
        switch (type) {
            case INT, BOOL:
                size = "3";
                str = "@strs";
                break;
            case DOUBLE:
                size = "4";
                str = "@strsd";
                break;
            case STRING:
                size = "3";
                str = "@.str.format_s";
                break;
            default:
                System.err.println("Unsupported type for scanf: " + type);
                return;
        }

        main_text += "%" + reg + " = call i32 (ptr, ...) @__isoc99_scanf(ptr getelementptr inbounds ([" + size + " x i8], ptr " + str + ", i32 0, i32 0), ptr " + id + ")\n";
        reg++;
    }

    /*
     * ============================================================================
     * UTILITY AND GENERATION METHODS
     * ============================================================================
     */

    /**
     * Resets all static variables to initial state.
     * Used primarily for testing purposes.
     */
    static void reset() {
        header_text = "";
        main_text = "";
        reg = 1;
    }

    /**
     * Generates complete LLVM IR code with all necessary declarations and runtime functions.
     * Combines header declarations with main code body.
     */
    static String generate() {
        String text = "";
        // Runtime function declarations
        text += "declare i32 @printf(i8*, ...)\n";
        text += "declare i32 @__isoc99_scanf(i8*, ...)\n";

        // Format string constants for printf
        text += "@strpi = constant [4 x i8] c\"%d\\0A\\00\"\n";      // Integer format
        text += "@strpd = constant [4 x i8] c\"%f\\0A\\00\"\n";      // Double format
        text += "@strs = constant [3 x i8] c\"%d\\00\"\n";           // Integer input format
        text += "@strsd = constant [4 x i8] c\"%lf\\00\"\n";         // Double input format
        text += "@strpf = constant [4 x i8] c\"%f\\0A\\00\"\n";      // Float format
        text += "@.strps = private unnamed_addr constant [4 x i8] c\"%s\\0A\\00\"\n";  // String format
        text += "@str_space = constant [2 x i8] c\" \\00\"\n";       // Space character

        // Memory operation function declarations
        text += "declare void @llvm.memcpy.p0.p0.i64(ptr noalias nocapture writeonly, ptr noalias nocapture readonly, i64, i1 immarg)\n";
        text += "declare void @llvm.memset.p0.i64(ptr nocapture writeonly, i8, i64, i1 immarg)\n";

        // String input format
        text += "@.str.format_s = private unnamed_addr constant [3 x i8] c\"%s\\00\"\n";

        // Add generated header and main code
        text += header_text;
        text += main_text;

        return text;
    }
}