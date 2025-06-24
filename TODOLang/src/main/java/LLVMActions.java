import org.antlr.v4.runtime.tree.ParseTreeListener;

import java.util.HashMap;
import java.util.List;
import java.util.Stack;
import java.util.ArrayList;

/**
 * Enumeration defining all supported variable types in TODOLang.
 * Used for type checking, code generation, and semantic analysis.
 */
enum VarType {
    INT,        // 32-bit signed integer
    DOUBLE,     // 64-bit double-precision floating-point
    FLOAT32,    // 32-bit single-precision floating-point
    BOOL,       // Boolean (true/false)
    STRING,     // String type with fixed buffer size
    UNKNOWN,    // Type resolution failed or error state
    SYMBOL,     // Operators and symbols in expressions
    VARIABLE,   // Reference to a declared variable
    VOID        // Void type for functions with no return value
}

/**
 * Value class representing typed values in TODOLang.
 * Used for storing literals, variables, and intermediate expression results.
 */
class Value {
    public String name;     // Value content (literal value, variable name, or register)
    public VarType type;    // Type of the value
    public int length;      // Array size (-1 for non-arrays) or string length

    /**
     * Constructor for simple values (non-arrays).
     */
    public Value(String name, VarType type) {
        this.name = name;
        this.type = type;
        this.length = -1;  // Indicates this is not an array
    }

    /**
     * Constructor for arrays or strings with specified length.
     */
    public Value(String name, VarType type, int length) {
        this.name = name;
        this.type = type;
        this.length = length;
    }
}

/**
 * Function metadata class storing function signature information.
 * Used for function declaration validation and call type checking.
 */
class functionValue {
    public VarType type;        // Return type of the function
    public List<VarType> args;  // Parameter types in declaration order

    public functionValue(VarType type, List<VarType> args) {
        this.type = type;
        this.args = args;
    }
}

/**
 * LLVM Code Generator and Semantic Analyzer for TODOLang
 *
 * This class extends ANTLR's base listener to traverse the parse tree and:
 * - Perform semantic analysis (type checking, scope management)
 * - Generate LLVM IR code through LLVMGenerator calls
 * - Handle variable declarations and function definitions
 * - Manage expression evaluation and control flow
 * - Validate array operations and function calls
 *
 * The class uses stacks for expression evaluation and scoped hash maps
 * for variable and function symbol table management.
 */
public class LLVMActions extends TODOLangBaseListener implements ParseTreeListener {

    /*
     * ============================================================================
     * SYMBOL TABLE AND SCOPE MANAGEMENT
     * ============================================================================
     */

    // Scope management - list of hash maps representing nested scopes
    List<HashMap<String, Value>> scope = new ArrayList<>();

    // Expression evaluation stacks
    Stack<Value> stack = new Stack<>();        // Values and intermediate results
    Stack<VarType> typeStack = new Stack<>();  // Type information for declarations

    // Function symbol table - maps function names to their signatures
    HashMap<String, functionValue> functions = new HashMap<>();

    /*
     * ============================================================================
     * VARIABLE MANAGEMENT METHODS
     * ============================================================================
     */

    /**
     * Adds a variable to the current (innermost) scope.
     * Used for both local and global variable declarations.
     */
    public void addVariable(String name, Value value) {
        scope.get(scope.size() - 1).put(name, value);
    }

    /**
     * Retrieves the LLVM register or global name for a variable.
     * Searches from innermost to outermost scope for variable resolution.
     */
    public String getVarRegister(String varName) {
        if (variableExists(varName)) {
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    return scope.get(i).get(varName).name;
                }
            }
        } else {
            error(0, "Variable " + varName + " was not declared");
            return "null";
        }
        return "null";
    }

    /**
     * Gets the type of a declared variable.
     * Performs scope-based lookup from innermost to outermost scope.
     */
    public VarType getVarType(String varName) {
        if (variableExists(varName)) {
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    return scope.get(i).get(varName).type;
                }
            }
        } else {
            error(0, "Variable " + varName + " was not declared");
        }
        return VarType.UNKNOWN;
    }

    /**
     * Sets the length property for array variables.
     * Used for array size tracking and bounds checking.
     */
    public void setVarLength(String varName, int length) {
        if (variableExists(varName)) {
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    scope.get(i).get(varName).length = length;
                }
            }
        } else {
            error(0, "Variable " + varName + " was not declared");
        }
    }

    /**
     * Checks if a variable exists in any accessible scope.
     * Returns true if variable is found in current or outer scopes.
     */
    public boolean variableExists(String variableName) {
        for (int i = scope.size() - 1; i >= 0; i--) {
            if (scope.get(i).containsKey(variableName)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if a variable exists in the current (innermost) scope only.
     * Used to prevent redeclaration within the same scope.
     */
    public boolean variableExistsInScope(String varName) {
        return scope.get(scope.size() - 1).containsKey(varName);
    }

    /*
     * ============================================================================
     * VALUE LOADING AND TYPE CHECKING
     * ============================================================================
     */

    /**
     * Loads a value into a register if it's a variable, otherwise returns the literal.
     * Central method for converting Value objects to LLVM operands.
     */
    private String loadValue(Value value) {
        if (isVariable(value)) {
            LLVMGenerator.loadVariable(getVarRegister(value.name), getVarType(value.name));
            return "%" + (LLVMGenerator.reg - 1);
        }
        return value.name;
    }

    /**
     * Checks if two values have compatible types for operations.
     * Returns the common type if compatible, UNKNOWN if incompatible.
     * No automatic type promotion is performed.
     */
    public VarType checkTypes(Value v1, Value v2) {
        VarType resolvedType1 = resolveType(v1);
        VarType resolvedType2 = resolveType(v2);

        if (resolvedType1 == resolvedType2 && resolvedType1 != VarType.UNKNOWN) {
            return resolvedType1;
        } else {
            return VarType.UNKNOWN;
        }
    }

    /**
     * Resolves the actual type of a value, handling variable lookups.
     * Converts VARIABLE type to the actual declared type of the variable.
     */
    private VarType resolveType(Value value) {
        if (value.type != VarType.VARIABLE) {
            return value.type;
        }

        VarType variableType = getVarType(value.name);
        return variableType != null ? variableType : VarType.UNKNOWN;
    }

    /**
     * Checks if a Value object represents a variable reference.
     */
    public boolean isVariable(Value value) {
        return value.type == VarType.VARIABLE;
    }

    /*
     * ============================================================================
     * FUNCTION MANAGEMENT
     * ============================================================================
     */

    /**
     * Registers a function in the symbol table with its signature.
     */
    public void createFunctionEntry(String functionName, VarType type, List<VarType> args) {
        functions.put(functionName, new functionValue(type, args));
    }

    /**
     * Checks if a function has been declared.
     */
    public boolean functionExists(String functionName) {
        return functions.containsKey(functionName);
    }

    /**
     * Gets the parameter types for a declared function.
     */
    public List<VarType> getFunctionArgs(String functionName) {
        return functions.get(functionName).args;
    }

    /**
     * Gets the return type for a declared function.
     */
    public VarType getFunctionType(String functionName) {
        return functions.get(functionName).type;
    }

    /*
     * ============================================================================
     * ARRAY HANDLING METHODS
     * ============================================================================
     */

    /**
     * Populates array initializer values from the evaluation stack.
     * Validates that all values match the declared array type.
     */
    public void populateArrayArgs(ArrayList<String> arrayArgs, VarType declaredType, TODOLangParser.DeclarationContext ctx, Stack<Value> currentStack) {
        while (!currentStack.isEmpty()) {
            Value value = currentStack.pop();
            if (value.type == declaredType) {
                arrayArgs.add(0, value.name);
            } else {
                error(ctx.getStart().getLine(), "Type mismatch for global array value");
            }
        }
    }

    /**
     * Gets the length of an array variable.
     * Returns -1 if variable is not an array or doesn't exist.
     */
    public int getArrayLength(String varName) {
        if (variableExists(varName)) {
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    return scope.get(i).get(varName).length;
                }
            }
        } else {
            error(0, "Variable " + varName + " was not declared");
            return -1;
        }
        return -1;
    }

    /**
     * Loads an array element value into a register.
     * Generates getelementptr and load instructions for array access.
     */
    public void loadArrayIndex(String id, String size, String index, VarType type) {
        LLVMGenerator.getPointerToArrayElement(id, size, index, type);
        LLVMGenerator.loadVariable("%" + (LLVMGenerator.reg - 1), type);
    }

    /*
     * ============================================================================
     * PARSE TREE LISTENER OVERRIDES - PROGRAM STRUCTURE
     * ============================================================================
     */

    /**
     * Program entry point - creates global scope and initializes symbol tables.
     */
    @Override
    public void enterProgram(TODOLangParser.ProgramContext ctx) {
        scope.add(new HashMap<>());
    }

    /**
     * Program exit point - generates final LLVM IR code and outputs result.
     */
    @Override
    public void exitProgram(TODOLangParser.ProgramContext ctx) {
        if (!scope.isEmpty()) {
            scope.remove(scope.size() - 1);
        }
        System.out.println(LLVMGenerator.generate());
    }

    /**
     * Block entry - creates new local scope for nested blocks.
     */
    @Override
    public void enterBlock(TODOLangParser.BlockContext ctx) {
        scope.add(new HashMap<>());
    }

    /**
     * Block exit - removes local scope, restoring previous scope.
     */
    @Override
    public void exitBlock(TODOLangParser.BlockContext ctx) {
        if (!scope.isEmpty()) {
            scope.remove(scope.size() - 1);
        }
    }

    /*
     * ============================================================================
     * ERROR HANDLING
     * ============================================================================
     */

    /**
     * Reports compilation errors with line number and message.
     * Terminates compilation on any error.
     */
    void error(int line, String msg) {
        System.err.println("Error, line" + line + ", " + msg);
        System.exit(1);
    }

    /*
     * ============================================================================
     * TYPE RECOGNITION
     * ============================================================================
     */

    /**
     * Processes type specifiers and pushes recognized types onto type stack.
     * Used in variable declarations and function signatures.
     */
    @Override
    public void exitType(TODOLangParser.TypeContext ctx) {
        if (ctx.INTEGER_TYPE() != null) {
            typeStack.push(VarType.INT);
        } else if (ctx.BOOL_TYPE() != null) {
            typeStack.push(VarType.BOOL);
        } else if (ctx.DOUBLE_TYPE() != null) {
            typeStack.push(VarType.DOUBLE);
        } else if (ctx.VOID_TYPE() != null) {
            typeStack.push(VarType.VOID);
        } else if (ctx.FLOAT32_TYPE() != null) {
            typeStack.push(VarType.FLOAT32);
        } else if (ctx.STRING_TYPE() != null) {
            typeStack.push(VarType.STRING);
        } else {
            error(ctx.getStart().getLine(), "incorrect type");
        }
    }

    /*
     * ============================================================================
     * PRIMARY EXPRESSION HANDLING
     * ============================================================================
     */

    /**
     * Processes primary expressions (literals, identifiers, etc.).
     * Creates appropriate Value objects and pushes them onto the evaluation stack.
     * Handles: numbers, real numbers, strings, booleans, null, and variable references.
     */
    @Override
    public void exitPrimary(TODOLangParser.PrimaryContext ctx) {
        if (ctx.arrayAccess() != null || ctx.getChildCount() != 1 || ctx.functionCall() != null) {
            return; // Handled by specialized methods
        }

        Value value;
        String text;

        if (ctx.NUMBER() != null) {
            value = new Value(ctx.NUMBER().getText(), VarType.INT);
        } else if (ctx.REAL_NUMBER() != null) {
            text = ctx.REAL_NUMBER().getText();
            VarType type = text.endsWith("f") || text.endsWith("F") ? VarType.FLOAT32 : VarType.DOUBLE;
            value = new Value(text.replaceAll("[fF]", ""), type);
        } else if (ctx.STRING_LITERAL() != null) {
            text = ctx.STRING_LITERAL().getText().replace("\"", "");
            LLVMGenerator.declareStringLiteral(text, text.length());
            value = new Value("@.str." + (LLVMGenerator.header_reg - 1), VarType.STRING, text.length());
        } else if (ctx.TRUE() != null) {
            value = new Value("1", VarType.BOOL);
        } else if (ctx.FALSE() != null) {
            value = new Value("0", VarType.BOOL);
        } else if (ctx.NULL() != null) {
            value = new Value(ctx.NULL().getText(), VarType.UNKNOWN);
        } else if (ctx.ID() != null) {
            text = ctx.ID().getText();
            if (variableExists(text)) {
                value = new Value(text, VarType.VARIABLE);
            } else {
                error(ctx.getStart().getLine(), "Variable " + text + " is not declared");
                return;
            }
        } else {
            error(ctx.getStart().getLine(), "Incorrect primary");
            return;
        }

        stack.push(value);
    }

    /*
     * ============================================================================
     * ARRAY ACCESS HANDLING
     * ============================================================================
     */

    /**
     * Processes array access expressions.
     * Creates Value objects representing array element references.
     */
    @Override
    public void exitArrayAccess(TODOLangParser.ArrayAccessContext ctx) {
        String id = ctx.ID().getText();
        String index = ctx.NUMBER().getText();

        if (variableExists(id)) {
            stack.push(new Value(id, VarType.VARIABLE, Integer.parseInt(index)));
        } else {
            error(ctx.getStart().getLine(), "Array " + id + " is not declared");
        }
    }

    /*
     * ============================================================================
     * ASSIGNMENT OPERATIONS
     * ============================================================================
     */

    /**
     * Handles assignment operations for variables and array elements.
     * Supports:
     * - Variable to variable assignment
     * - Literal to variable assignment
     * - Array element access and assignment
     * - String buffer operations
     * Performs type checking and generates appropriate LLVM store instructions.
     */
    @Override
    public void exitAssignment(TODOLangParser.AssignmentContext ctx) {
        if (ctx.arrayAccess() != null) {
            handleArrayAssignment(ctx);
        } else {
            handleVariableAssignment(ctx);
        }
    }

    /**
     * Handles assignment to and from array elements.
     */
    private void handleArrayAssignment(TODOLangParser.AssignmentContext ctx) {
        if (ctx.ID() == null) {
            // Assignment to array element
            Value value = stack.pop();
            Value targetArray = stack.pop();
            String targetId = getVarRegister(targetArray.name);
            String targetSize = Integer.toString(getArrayLength(targetArray.name));
            String targetIndex = Integer.toString(targetArray.length);

            if (getVarType(targetArray.name) == value.type) {
                LLVMGenerator.getPointerToArrayElement(targetId, targetSize, targetIndex, value.type);
                LLVMGenerator.assignVal("%" + (LLVMGenerator.reg - 1), value.name, value.type);
            } else if (value.type == VarType.VARIABLE && getVarType(value.name) == getVarType(targetArray.name)) {
                handleVariableToArrayAssignment(value, targetArray, targetId, targetSize, targetIndex);
            }
        } else {
            // Assignment from array element to variable
            String varName = ctx.ID().getText();
            Value arrayValue = stack.pop();
            String arrayId = getVarRegister(arrayValue.name);
            String arraySize = Integer.toString(getArrayLength(arrayValue.name));
            String arrayIndex = Integer.toString(arrayValue.length);

            if (arrayValue.type == getVarType(varName)) {
                if (arrayValue.length >= 0 && arrayValue.length < getArrayLength(arrayValue.name)) {
                    LLVMGenerator.getPointerToArrayElement(arrayId, arraySize, arrayIndex, arrayValue.type);
                    LLVMGenerator.loadVariable("%" + (LLVMGenerator.reg - 1), arrayValue.type);
                    LLVMGenerator.assignVal(getVarRegister(varName), "%" + (LLVMGenerator.reg - 1), arrayValue.type);
                }
            } else {
                error(ctx.getStart().getLine(), "Type mismatch");
            }
        }
    }

    /**
     * Handles assignment from variable to array element.
     */
    private void handleVariableToArrayAssignment(Value value, Value targetArray, String targetId, String targetSize, String targetIndex) {
        if (getArrayLength(value.name) != -1) {
            String valueId = getVarRegister(value.name);
            String valueSize = Integer.toString(getArrayLength(value.name));
            String valueIndex = Integer.toString(value.length);

            loadArrayIndex(valueId, valueSize, valueIndex, getVarType(targetArray.name));
            String register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.getPointerToArrayElement(targetId, targetSize, targetIndex, getVarType(targetArray.name));
            LLVMGenerator.assignVal("%" + (LLVMGenerator.reg - 1), register, getVarType(targetArray.name));
        } else {
            String valueId = loadValue(value);
            LLVMGenerator.getPointerToArrayElement(targetId, targetSize, targetIndex, getVarType(targetArray.name));
            LLVMGenerator.assignVal("%" + (LLVMGenerator.reg - 1), valueId, getVarType(targetArray.name));
        }
    }

    /**
     * Handles standard variable assignment.
     */
    private void handleVariableAssignment(TODOLangParser.AssignmentContext ctx) {
        String varName = ctx.ID().getText();
        if (variableExists(varName)) {
            Value value = stack.pop();
            VarType varType = getVarType(varName);

            if (value.type == varType) {
                if (value.type == VarType.STRING) {
                    setVarLength(varName, value.length);
                    LLVMGenerator.initializeStringBuffer(getVarRegister(varName), value.name, value.length);
                } else {
                    LLVMGenerator.assignVal(getVarRegister(varName), value.name, varType);
                }
            } else if (value.type == VarType.VARIABLE) {
                handleVariableToVariableAssignment(varName, value, varType);
            } else {
                error(ctx.getStart().getLine(), "Cannot assign " + value.type + " to " + varType);
            }
        } else {
            error(ctx.getStart().getLine(), "Variable " + varName + " is not declared");
        }
    }

    /**
     * Handles assignment from one variable to another.
     */
    private void handleVariableToVariableAssignment(String varName, Value value, VarType varType) {
        if (getArrayLength(value.name) != -1 && getVarType(value.name) != VarType.STRING) {
            if (value.length >= 0 && value.length < getArrayLength(value.name)) {
                loadArrayIndex(getVarRegister(value.name), Integer.toString(getArrayLength(value.name)), Integer.toString(value.length), varType);
            }
            LLVMGenerator.assignVal(getVarRegister(varName), "%" + (LLVMGenerator.reg - 1), varType);
        } else if (getVarType(value.name) == VarType.STRING) {
            setVarLength(varName, value.length);
            LLVMGenerator.copyStringBuffer(getVarRegister(value.name), getVarRegister(varName));
        } else {
            loadValue(value);
            LLVMGenerator.assignVal(getVarRegister(varName), "%" + (LLVMGenerator.reg - 1), varType);
        }
    }

    /*
     * ============================================================================
     * VARIABLE DECLARATIONS
     * ============================================================================
     */

    /**
     * Handles variable and array declarations with optional initialization.
     * Supports both global and local declarations with type checking.
     * Handles arrays, strings, and primitive types with proper LLVM generation.
     */
    @Override
    public void exitDeclaration(TODOLangParser.DeclarationContext ctx) {
        VarType declaredType = typeStack.pop();
        String variableName = ctx.ID().getText();

        if (scope.size() == 1) { // Global scope
            handleGlobalDeclaration(ctx, declaredType, variableName);
        } else { // Local scope
            handleLocalDeclaration(ctx, declaredType, variableName);
        }
    }

    /**
     * Handles global variable declarations.
     */
    private void handleGlobalDeclaration(TODOLangParser.DeclarationContext ctx, VarType declaredType, String variableName) {
        if (!variableExists(variableName)) {
            if (ctx.NUMBER() != null) {
                handleGlobalArrayDeclaration(ctx, declaredType, variableName);
            } else {
                handleGlobalVariableDeclaration(ctx, declaredType, variableName);
            }
        }
    }

    /**
     * Handles global array declarations.
     */
    private void handleGlobalArrayDeclaration(TODOLangParser.DeclarationContext ctx, VarType declaredType, String variableName) {
        int numValues = Integer.parseInt(ctx.NUMBER().getText());
        if (numValues <= 0) {
            error(ctx.getStart().getLine(), "Invalid declared num of values in array");
            return;
        }

        ArrayList<String> arrayArgs = new ArrayList<>();
        if (ctx.arrayInitializer() != null) {
            if (stack.size() == numValues) {
                populateArrayArgs(arrayArgs, declaredType, ctx, stack);
                addVariable(variableName, new Value("@" + variableName, declaredType, numValues));
                LLVMGenerator.declareGlobalArrayVariable("@" + variableName, declaredType, ctx.NUMBER().getText(), arrayArgs);
            } else {
                error(ctx.getStart().getLine(), "Incorrect number of values in array");
            }
        } else {
            addVariable(variableName, new Value("@" + variableName, declaredType, numValues));
            LLVMGenerator.declareGlobalArrayVariable("@" + variableName, declaredType, ctx.NUMBER().getText(), arrayArgs);
        }
    }

    /**
     * Handles global variable declarations.
     */
    private void handleGlobalVariableDeclaration(TODOLangParser.DeclarationContext ctx, VarType declaredType, String variableName) {
        if (ctx.expression() != null) {
            Value value = stack.pop();
            if (value.type == declaredType) {
                addVariable(variableName, new Value("@" + variableName, declaredType));
                LLVMGenerator.declareGlobalVariable("@" + variableName, declaredType, value.name);
            } else {
                error(ctx.getStart().getLine(), "Type mismatch for global variable");
            }
        } else {
            addVariable(variableName, new Value("@" + variableName, declaredType));
            String defaultValue = switch (declaredType) {
                case INT, BOOL -> "0";
                case DOUBLE -> "0.0";
                default -> throw new IllegalStateException("Unknown type: " + declaredType);
            };
            LLVMGenerator.declareGlobalVariable("@" + variableName, declaredType, defaultValue);
        }
    }

    /**
     * Handles local variable declarations.
     */
    private void handleLocalDeclaration(TODOLangParser.DeclarationContext ctx, VarType declaredType, String variableName) {
        if (!variableExistsInScope(variableName)) {
            if (ctx.NUMBER() != null) {
                handleLocalArrayDeclaration(ctx, declaredType, variableName);
            } else if (declaredType == VarType.STRING) {
                handleStringDeclaration(ctx, declaredType, variableName);
            } else {
                handleLocalVariableDeclaration(ctx, declaredType, variableName);
            }
        } else {
            error(ctx.getStart().getLine(), "Variable already declared in this scope");
        }
    }

    /**
     * Handles local array declarations.
     */
    private void handleLocalArrayDeclaration(TODOLangParser.DeclarationContext ctx, VarType declaredType, String variableName) {
        int numValues = Integer.parseInt(ctx.NUMBER().getText());
        if (numValues <= 0) {
            error(ctx.getStart().getLine(), "Invalid declared num of values in array");
            return;
        }

        ArrayList<String> arrayArgs = new ArrayList<>();
        LLVMGenerator.declareLocalArrayVariable(declaredType, ctx.NUMBER().getText());
        String register = "%" + (LLVMGenerator.reg - 1);
        addVariable(variableName, new Value(register, declaredType, numValues));

        if (ctx.arrayInitializer() != null) {
            if (stack.size() == numValues) {
                populateArrayArgs(arrayArgs, declaredType, ctx, stack);
                for (int i = 0; i < arrayArgs.size(); i++) {
                    LLVMGenerator.getPointerToArrayElement(register, ctx.NUMBER().getText(), String.valueOf(i), declaredType);
                    String tmpRegister = "%" + (LLVMGenerator.reg - 1);
                    LLVMGenerator.assignVal(tmpRegister, arrayArgs.get(i), declaredType);
                }
            } else {
                error(ctx.getStart().getLine(), "Incorrect number of values in array");
            }
        }
    }

    /**
     * Handles string variable declarations with buffer initialization.
     */
    private void handleStringDeclaration(TODOLangParser.DeclarationContext ctx, VarType declaredType, String variableName) {
        int length = 0;
        String literal;

        LLVMGenerator.declareString();
        String register = "%" + (LLVMGenerator.reg - 1);

        if (ctx.expression() == null) {
            LLVMGenerator.declareStringLiteral("", length);
            literal = "@.str." + (LLVMGenerator.header_reg - 1);
            addVariable(variableName, new Value(register, declaredType, length));
            LLVMGenerator.initializeStringBuffer(register, literal, length);
        } else {
            if (stack.size() == 3) {
                // Handle string concatenation
            } else if (stack.size() > 3) {
                error(ctx.getStart().getLine(), "Invalid number of arguments for string concatenation");
            }

            Value value = stack.pop();
            if (value.type == VarType.STRING) {
                literal = "@.str." + (LLVMGenerator.header_reg - 1);
                length = value.length;
                addVariable(variableName, new Value(register, declaredType, length));
                LLVMGenerator.initializeStringBuffer(register, literal, length);
            } else if (value.type == VarType.VARIABLE && getVarType(value.name) == VarType.STRING) {
                LLVMGenerator.copyStringBuffer(getVarRegister(value.name), register);
                length = getArrayLength(value.name);
                addVariable(variableName, new Value(register, declaredType, length));
            } else {
                error(ctx.getStart().getLine(), "Type mismatch in string assignment");
            }
        }
    }

    /**
     * Handles local primitive variable declarations.
     */
    private void handleLocalVariableDeclaration(TODOLangParser.DeclarationContext ctx, VarType declaredType, String variableName) {
        LLVMGenerator.declareVariable(declaredType);
        String register = "%" + (LLVMGenerator.reg - 1);
        addVariable(variableName, new Value(register, declaredType));

        if (ctx.expression() != null) {
            Value value = stack.pop();
            if (value.type == VarType.VARIABLE) {
                VarType valueType = getVarType(value.name);
                if (declaredType == valueType) {
                    loadValue(value);
                    LLVMGenerator.assignVal(register, "%" + (LLVMGenerator.reg - 1), valueType);
                } else {
                    error(ctx.getStart().getLine(), "Type mismatch in assignment");
                }
            } else if (value.type == declaredType) {
                LLVMGenerator.assignVal(register, value.name, declaredType);
            } else {
                error(ctx.getStart().getLine(), "Type mismatch in assignment");
            }
        }
    }

    /*
     * ============================================================================
     * UNARY OPERATIONS
     * ============================================================================
     */

    /**
     * Handles unary operations (negation and logical NOT).
     * Processes unary minus for numeric types and logical NOT for boolean types.
     */
    @Override
    public void exitUnary(TODOLangParser.UnaryContext ctx) {
        if (ctx.MINUS() != null) {
            Value value = stack.pop();
            handleUnaryMinus(value);
        } else if (ctx.NOT() != null) {
            Value value = stack.pop();
            handleLogicalNot(value);
        }
    }

    /**
     * Handles unary minus operation for numeric values and variables.
     */
    private void handleUnaryMinus(Value value) {
        if (value.type == VarType.INT || value.type == VarType.DOUBLE) {
            handleNumericNegation(value);
        } else if (value.type == VarType.VARIABLE) {
            handleVariableNegation(value);
        }
    }

    /**
     * Handles numeric negation for literal values and register values.
     */
    private void handleNumericNegation(Value value) {
        if (value.name.startsWith("%")) {
            LLVMGenerator.negVal(value.name, value.type);
            stack.push(new Value("%" + (LLVMGenerator.reg - 1), value.type));
        } else {
            value.name = "-" + value.name;
            stack.push(value);
        }
    }

    /**
     * Handles negation of variable values.
     */
    private void handleVariableNegation(Value value) {
        String variableName = value.name;
        String register;
        LLVMGenerator.negVal(loadValue(value), getVarType(variableName));
        register = "%" + (LLVMGenerator.reg - 1);
        LLVMGenerator.assignVal(getVarRegister(variableName), register, getVarType(variableName));
        stack.push(value);
    }

    /**
     * Handles logical NOT operation for boolean values.
     */
    private void handleLogicalNot(Value value) {
        if (value.type == VarType.BOOL) {
            value.name = value.name.equals("1") ? "false" : "true";
            stack.push(value);
        } else if (value.type == VarType.VARIABLE && getVarType(value.name) == VarType.BOOL) {
            String variableName = value.name;
            LLVMGenerator.not_bool(loadValue(value));
            String register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.assignVal(getVarRegister(variableName), register, getVarType(variableName));
            stack.push(value);
        }
    }

    /*
     * ============================================================================
     * TYPE CASTING
     * ============================================================================
     */

    /**
     * Handles explicit type casting between compatible types.
     * Supports conversions between int, double, and bool types.
     */
    @Override
    public void exitTypeCast(TODOLangParser.TypeCastContext ctx) {
        VarType targetType = typeStack.pop();
        Value value = stack.pop();

        if (value.type == VarType.VARIABLE) {
            VarType sourceType = getVarType(value.name);

            if (sourceType == VarType.DOUBLE && targetType == VarType.INT) {
                LLVMGenerator.fptosi(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
            } else if (sourceType == VarType.INT && targetType == VarType.DOUBLE) {
                LLVMGenerator.sitofp(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.DOUBLE));
            } else if (sourceType == VarType.BOOL && targetType == VarType.INT) {
                LLVMGenerator.zext_bool_to_int(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
            } else if (sourceType == VarType.BOOL && targetType == VarType.DOUBLE) {
                LLVMGenerator.zext_bool_to_double(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.DOUBLE));
            }
        } else {
            error(ctx.getStart().getLine(), "Cannot cast this value");
        }
    }

    /*
     * ============================================================================
     * INPUT/OUTPUT OPERATIONS
     * ============================================================================
     */

    /**
     * Handles print statements for variables, arrays, and array elements.
     * Supports printing of all primitive types and automatic array iteration.
     */
    @Override
    public void exitPrintStatement(TODOLangParser.PrintStatementContext ctx) {
        if (ctx.arrayAccess() != null) {
            handleArrayElementPrint();
        } else {
            handleVariablePrint(ctx);
        }
    }

    /**
     * Handles printing of specific array elements.
     */
    private void handleArrayElementPrint() {
        Value arrayValue = stack.pop();
        if (variableExists(arrayValue.name)) {
            String id = getVarRegister(arrayValue.name);
            String size = Integer.toString(getArrayLength(arrayValue.name));
            String index = Integer.toString(arrayValue.length);

            LLVMGenerator.getPointerToArrayElement(id, size, index, getVarType(arrayValue.name));
            LLVMGenerator.printfVal("%" + (LLVMGenerator.reg - 1), getVarType(arrayValue.name));
        } else {
            error(0, "Array " + arrayValue.name + " is not declared");
        }
    }

    /**
     * Handles printing of variables and entire arrays.
     */
    private void handleVariablePrint(TODOLangParser.PrintStatementContext ctx) {
        String variableName = ctx.ID().getText();

        if (variableExists(variableName)) {
            if (getArrayLength(variableName) != -1 && getVarType(variableName) != VarType.STRING) {
                // Print entire array
                String id = getVarRegister(variableName);
                for (int i = 0; i < getArrayLength(variableName); i++) {
                    LLVMGenerator.getPointerToArrayElement(id, Integer.toString(getArrayLength(variableName)), Integer.toString(i), getVarType(variableName));
                    LLVMGenerator.printfVal("%" + (LLVMGenerator.reg - 1), getVarType(variableName));
                }
            } else {
                // Print single variable
                VarType variableType = getVarType(variableName);
                LLVMGenerator.printfVal(getVarRegister(variableName), variableType);
            }
        } else {
            error(ctx.getStart().getLine(), "Variable " + variableName + " is not declared");
        }
    }

    /**
     * Handles read statements for variables and array elements.
     * Generates scanf calls with appropriate format specifiers.
     */
    @Override
    public void exitReadStatement(TODOLangParser.ReadStatementContext ctx) {
        if (ctx.arrayAccess() != null) {
            handleArrayElementRead();
        } else {
            handleVariableRead(ctx);
        }
    }

    /**
     * Handles reading input into specific array elements.
     */
    private void handleArrayElementRead() {
        Value arrayValue = stack.pop();
        if (variableExists(arrayValue.name)) {
            String id = getVarRegister(arrayValue.name);
            String size = Integer.toString(getArrayLength(arrayValue.name));
            String index = Integer.toString(arrayValue.length);

            if (getArrayLength(arrayValue.name) < arrayValue.length) {
                error(0, "Array out of bounds.");
            }

            LLVMGenerator.getPointerToArrayElement(id, size, index, getVarType(arrayValue.name));
            LLVMGenerator.scanfVar("%" + (LLVMGenerator.reg - 1), getVarType(arrayValue.name));
        } else {
            error(0, "Array " + arrayValue.name + " is not declared");
        }
    }

    /**
     * Handles reading input into variables.
     */
    private void handleVariableRead(TODOLangParser.ReadStatementContext ctx) {
        String variableName = ctx.ID().getText();

        if (variableExists(variableName)) {
            VarType variableType = getVarType(variableName);
            LLVMGenerator.scanfVar(getVarRegister(variableName), variableType);
        } else {
            error(ctx.getStart().getLine(), "Variable " + variableName + " is not declared");
        }
    }

    /*
     * ============================================================================
     * ARITHMETIC EXPRESSION OPERATORS
     * ============================================================================
     */

    /**
     * Processes addition and subtraction operators.
     * Pushes operator symbols onto the stack for later expression evaluation.
     */
    @Override
    public void exitAddsub(TODOLangParser.AddsubContext ctx) {
        if (ctx.PLUS() != null) {
            stack.push(new Value("+", VarType.SYMBOL));
        } else if (ctx.MINUS() != null) {
            stack.push(new Value("-", VarType.SYMBOL));
        } else {
            error(ctx.getStart().getLine(), "Invalid symbol");
        }
    }

    /**
     * Processes multiplication and division operators.
     * Pushes operator symbols onto the stack for later expression evaluation.
     */
    @Override
    public void exitMuldiv(TODOLangParser.MuldivContext ctx) {
        if (ctx.MUL() != null) {
            stack.push(new Value("*", VarType.SYMBOL));
        } else if (ctx.DIV() != null) {
            stack.push(new Value("/", VarType.SYMBOL));
        } else {
            error(ctx.getStart().getLine(), "Invalid symbol");
        }
    }

    /*
     * ============================================================================
     * ARITHMETIC EXPRESSION EVALUATION
     * ============================================================================
     */

    /**
     * Evaluates addition and subtraction expressions.
     * Handles left-to-right evaluation with proper type checking.
     */
    @Override
    public void exitTerm(TODOLangParser.TermContext ctx) {
        int children = ctx.getChildCount();
        if (children > 1) {
            Stack<Value> tmpStack = new Stack<>();
            for (int i = 0; i < children; i++) {
                tmpStack.push(stack.pop());
            }
            stack.push(tmpStack.pop());
            while (!tmpStack.isEmpty()) {
                Value op = tmpStack.pop();
                Value v1 = stack.pop();
                Value v2 = tmpStack.pop();
                if (op.type == VarType.SYMBOL) {
                    switch (op.name) {
                        case "+":
                            performAdd(v1, v2, ctx);
                            break;
                        case "-":
                            performSub(v1, v2, ctx);
                            break;
                        default:
                            error(ctx.getStart().getLine(), "Unknown operator");
                            break;
                    }
                }
            }
        }
    }

    /**
     * Performs addition operation with type checking.
     * Supports int, double, float32, and string concatenation.
     */
    private void performAdd(Value v1, Value v2, TODOLangParser.TermContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT -> generateAddCode(v1, v2, VarType.INT);
            case DOUBLE -> generateAddCode(v1, v2, VarType.DOUBLE);
            case FLOAT32 -> generateAddCode(v1, v2, VarType.FLOAT32);
            case STRING -> generateAddCode(v1, v2, VarType.STRING);
            default -> error(ctx.getStart().getLine(), "Invalid types for addition");
        }
    }

    /**
     * Generates LLVM addition code for compatible types.
     */
    private void generateAddCode(Value v1, Value v2, VarType type) {
        if (type == VarType.STRING) {
            return; // String concatenation not fully implemented
        }
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.addVal(reg1, reg2, type);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), type));
    }

    /**
     * Performs subtraction operation with type checking.
     */
    private void performSub(Value v1, Value v2, TODOLangParser.TermContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT -> generateSubCode(v1, v2, VarType.INT);
            case DOUBLE -> generateSubCode(v1, v2, VarType.DOUBLE);
            case FLOAT32 -> generateSubCode(v1, v2, VarType.FLOAT32);
            default -> error(ctx.getStart().getLine(), "Invalid types for subtraction");
        }
    }

    /**
     * Generates LLVM subtraction code for compatible types.
     */
    private void generateSubCode(Value v1, Value v2, VarType type) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.subVal(reg1, reg2, type);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), type));
    }

    /**
     * Evaluates multiplication and division expressions.
     * Handles left-to-right evaluation with proper type checking.
     */
    @Override
    public void exitFactor(TODOLangParser.FactorContext ctx) {
        int numChildren = ctx.getChildCount();

        if (numChildren > 1) {
            Stack<Value> tempStack = new Stack<>();

            for (int i = 0; i < numChildren; i++) {
                tempStack.push(stack.pop());
            }

            stack.push(tempStack.pop());

            while (!tempStack.isEmpty()) {
                Value operator = tempStack.pop();
                Value operand1 = stack.pop();
                Value operand2 = tempStack.pop();

                if (operator.type == VarType.SYMBOL) {
                    switch (operator.name) {
                        case "*":
                            performMultiplication(operand1, operand2, ctx);
                            break;
                        case "/":
                            performDivision(operand1, operand2, ctx);
                            break;
                        default:
                            error(ctx.getStart().getLine(), "Unknown operator in factor");
                            break;
                    }
                } else {
                    error(ctx.getStart().getLine(), "Expected an operator");
                }
            }
        }
    }

    /**
     * Performs multiplication operation with type checking.
     */
    private void performMultiplication(Value v1, Value v2, TODOLangParser.FactorContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                generateMultiplicationCode(v1, v2, VarType.INT);
                break;
            case DOUBLE:
                generateMultiplicationCode(v1, v2, VarType.DOUBLE);
                break;
            case FLOAT32:
                generateMultiplicationCode(v1, v2, VarType.FLOAT32);
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid types for multiplication");
                break;
        }
    }

    /**
     * Performs division operation with type checking.
     */
    private void performDivision(Value v1, Value v2, TODOLangParser.FactorContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                generateDivisionCode(v1, v2, VarType.INT);
                break;
            case DOUBLE:
                generateDivisionCode(v1, v2, VarType.DOUBLE);
                break;
            case FLOAT32:
                generateDivisionCode(v1, v2, VarType.FLOAT32);
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid types for division");
                break;
        }
    }

    /**
     * Generates LLVM multiplication code.
     */
    private void generateMultiplicationCode(Value v1, Value v2, VarType type) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.multVal(reg1, reg2, type);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), type));
    }

    /**
     * Generates LLVM division code.
     */
    private void generateDivisionCode(Value v1, Value v2, VarType type) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.divVal(reg1, reg2, type);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), type));
    }

    /*
     * ============================================================================
     * COMPARISON OPERATIONS
     * ============================================================================
     */

    /**
     * Processes comparison operators and pushes them onto the stack.
     */
    @Override
    public void enterComparison(TODOLangParser.ComparisonContext ctx) {
        if (ctx.getChildCount() > 1) {
            if (ctx.GREATER() != null) {
                stack.push(new Value(">", VarType.SYMBOL));
            } else if (ctx.GREATER_EQUAL() != null) {
                stack.push(new Value(">=", VarType.SYMBOL));
            } else if (ctx.LESS() != null) {
                stack.push(new Value("<", VarType.SYMBOL));
            } else if (ctx.LESS_EQUAL() != null) {
                stack.push(new Value("<=", VarType.SYMBOL));
            } else if (ctx.EQUAL() != null) {
                stack.push(new Value("==", VarType.SYMBOL));
            } else if (ctx.NOT_EQUAL() != null) {
                stack.push(new Value("!=", VarType.SYMBOL));
            } else {
                error(ctx.getStart().getLine(), "Invalid comparison operator");
            }
        }
    }

    /**
     * Evaluates comparison expressions and generates LLVM comparison instructions.
     */
    @Override
    public void exitComparison(TODOLangParser.ComparisonContext ctx) {
        int numChildren = ctx.getChildCount();
        if (numChildren > 1) {
            Stack<Value> tempStack = new Stack<>();

            for (int i = 0; i < numChildren; i++) {
                tempStack.push(stack.pop());
            }
            Value operator = tempStack.pop();
            Value v1 = tempStack.pop();
            Value v2 = tempStack.pop();

            if (operator.type == VarType.SYMBOL) {
                performComparison(v1, v2, operator, ctx);
            } else {
                error(ctx.getStart().getLine(), "Expected an operator");
            }
        }
    }

    /**
     * Performs comparison operation with type-specific LLVM instruction generation.
     */
    private void performComparison(Value v1, Value v2, Value operator, TODOLangParser.ComparisonContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                generateComparisonCode(v1, v2, operator, "i32");
                break;
            case DOUBLE:
                generateComparisonCode(v1, v2, operator, "double");
                break;
            case FLOAT32:
                generateComparisonCode(v1, v2, operator, "float");
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid types for comparison");
                break;
        }
    }

    /**
     * Generates type-specific LLVM comparison instructions.
     */
    private void generateComparisonCode(Value v1, Value v2, Value operator, String type) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        switch (type) {
            case "i32" -> LLVMGenerator.cmpI32(operator.name, reg1, reg2);
            case "double" -> LLVMGenerator.cmpDouble(operator.name, reg1, reg2);
            case "float" -> LLVMGenerator.cmpFloat(operator.name, reg1, reg2);
        }
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.BOOL));
    }

    /*
     * ============================================================================
     * CONDITIONAL STATEMENTS (IF/ELSE)
     * ============================================================================
     */

    /**
     * Enters conditional statement and determines if it's simple if or if-else.
     */
    @Override
    public void enterConditional(TODOLangParser.ConditionalContext ctx) {
        if (ctx.getChildCount() == 1) {
            stack.push(new Value("if", VarType.SYMBOL));
        } else if (ctx.getChildCount() == 2) {
            stack.push(new Value("if-else", VarType.SYMBOL));
        } else {
            error(ctx.getStart().getLine(), "Invalid number of children (problem with if statement)");
        }
    }

    /**
     * Exits conditional statement and generates end label.
     */
    @Override
    public void exitConditional(TODOLangParser.ConditionalContext ctx) {
        LLVMGenerator.startSection("end");
    }

    /**
     * Processes condition evaluation and generates branch instructions.
     */
    @Override
    public void exitCondition(TODOLangParser.ConditionContext ctx) {
        Value compare = stack.pop();
        Value condition = stack.pop();

        switch (condition.name) {
            case "if":
                LLVMGenerator.condStartIf(loadValue(compare));
                break;
            case "if-else":
                LLVMGenerator.condStartIfElse(loadValue(compare));
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid conditional");
        }
    }

    /**
     * Enters if block and generates true label.
     */
    @Override
    public void enterIfBlock(TODOLangParser.IfBlockContext ctx) {
        LLVMGenerator.startSection("true");
    }

    /**
     * Exits if block and generates branch to end.
     */
    @Override
    public void exitIfBlock(TODOLangParser.IfBlockContext ctx) {
        LLVMGenerator.breakSection("end");
    }

    /**
     * Enters else block and generates false label.
     */
    @Override
    public void enterElseBlock(TODOLangParser.ElseBlockContext ctx) {
        LLVMGenerator.startSection("false");
    }

    /**
     * Exits else block and generates branch to end.
     */
    @Override
    public void exitElseBlock(TODOLangParser.ElseBlockContext ctx) {
        LLVMGenerator.breakSection("end");
    }

    /*
     * ============================================================================
     * LOOP STATEMENTS
     * ============================================================================
     */

    /**
     * Enters loop and initializes loop counter and condition label.
     */
    @Override
    public void enterLoop(TODOLangParser.LoopContext ctx) {
        LLVMGenerator.declareVariable(VarType.INT);
        String reg = "%" + (LLVMGenerator.reg - 1);
        LLVMGenerator.assignVal(reg, "0", VarType.INT);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
        LLVMGenerator.breakSectionLoop();
    }

    /**
     * Enters loop condition section.
     */
    @Override
    public void enterLoopCondition(TODOLangParser.LoopConditionContext ctx) {
        LLVMGenerator.startSection("loop_condition");
    }

    /**
     * Exits loop condition and generates conditional branch.
     */
    @Override
    public void exitLoopCondition(TODOLangParser.LoopConditionContext ctx) {
        Value value = stack.pop();
        Value counter = stack.peek(); // Keep counter on stack for loop body

        if (value.type == VarType.INT) {
            LLVMGenerator.loadVariable(counter.name, counter.type);
            LLVMGenerator.cmpI32("<", "%" + (LLVMGenerator.reg - 1), loadValue(value));
            LLVMGenerator.condBreakLoop("%" + (LLVMGenerator.reg - 1));
        } else {
            error(ctx.getStart().getLine(), "Invalid type for loop condition");
        }
    }

    /**
     * Enters loop body section.
     */
    @Override
    public void enterLoopBlock(TODOLangParser.LoopBlockContext ctx) {
        LLVMGenerator.startSection("loop_body");
    }

    /**
     * Exits loop body, increments counter, and branches back to condition.
     */
    @Override
    public void exitLoopBlock(TODOLangParser.LoopBlockContext ctx) {
        Value counter = stack.pop();
        LLVMGenerator.loadVariable(counter.name, counter.type);
        LLVMGenerator.addVal("%" + (LLVMGenerator.reg - 1), "1", VarType.INT);
        LLVMGenerator.assignVal(counter.name, "%" + (LLVMGenerator.reg - 1), VarType.INT);
        LLVMGenerator.breakSection("loop_condition");
    }

    /**
     * Exits loop and generates exit label.
     */
    @Override
    public void exitLoop(TODOLangParser.LoopContext ctx) {
        LLVMGenerator.startSection("loop_exit");
    }

    /*
     * ============================================================================
     * FUNCTION CALLS
     * ============================================================================
     */

    /**
     * Processes function argument list and counts arguments.
     */
    @Override
    public void exitArgumentList(TODOLangParser.ArgumentListContext ctx) {
        int children = ctx.getChildCount();
        float numArgs = (float) (children * 0.5 + 0.5);
        children = (int) numArgs;
        stack.push(new Value(String.valueOf(children), VarType.INT));
    }

    /**
     * Handles function calls with argument validation and LLVM call generation.
     */
    @Override
    public void exitFunctionCall(TODOLangParser.FunctionCallContext ctx) {
        Value checkVal;
        List<VarType> checkArgs = new ArrayList<>();
        List<Value> args = new ArrayList<>();
        String varReg;

        String id = "@" + ctx.ID().getText();
        Value numArgs = stack.pop();
        int children = Integer.parseInt(numArgs.name);

        Stack<Value> tempStack = new Stack<>();

        // Collect arguments
        for (int i = 0; i < children; i++) {
            tempStack.push(stack.pop());
        }

        // Process arguments
        while (!tempStack.isEmpty()) {
            checkVal = tempStack.pop();

            if (checkVal.type == VarType.VARIABLE) {
                checkArgs.add(getVarType(checkVal.name));
                varReg = loadValue(checkVal);
                args.add(new Value(varReg, getVarType(checkVal.name)));
            } else {
                checkArgs.add(checkVal.type);
                args.add(checkVal);
            }
        }

        // Validate and generate call
        if (functionExists(id)) {
            if (checkArgs.equals(getFunctionArgs(id))) {
                LLVMGenerator.callFunction(getFunctionType(id), id, args);
                if (getFunctionType(id) != VarType.VOID) {
                    stack.push(new Value("%" + (LLVMGenerator.reg - 1), getFunctionType(id)));
                }
            }
        } else {
            error(ctx.getStart().getLine(), "Function was not declared before");
        }
    }

    /*
     * ============================================================================
     * FUNCTION DECLARATIONS
     * ============================================================================
     */

    /**
     * Enters function declaration and sets up function scope.
     */
    @Override
    public void enterFunctionDeclaration(TODOLangParser.FunctionDeclarationContext ctx) {
        scope.add(new HashMap<>());

        VarType funcType = determineFunctionType(ctx);
        String id = "@" + ctx.ID().getText();

        if (functionExists(id)) {
            error(ctx.getStart().getLine(), "Function was already declared before");
        } else {
            createFunctionEntry(id, funcType, new ArrayList<>());
            LLVMGenerator.defineFunc(id, funcType);
            stack.push(new Value(id, VarType.VARIABLE));

            if (ctx.parameterList() == null) {
                stack.pop();
                LLVMGenerator.addFuncParams(new ArrayList<>());
            }

            typeStack.push(funcType);
        }
    }

    /**
     * Determines function return type from parse tree context.
     */
    private VarType determineFunctionType(TODOLangParser.FunctionDeclarationContext ctx) {
        if (ctx.INTEGER_TYPE() != null) return VarType.INT;
        if (ctx.BOOL_TYPE() != null) return VarType.BOOL;
        if (ctx.DOUBLE_TYPE() != null) return VarType.DOUBLE;
        if (ctx.VOID_TYPE() != null) return VarType.VOID;
        if (ctx.DOUBLE_TYPE() != null) return VarType.FLOAT32;

        error(ctx.getStart().getLine(), "Invalid function type");
        return VarType.UNKNOWN;
    }

    /**
     * Processes function parameter and adds to stack.
     */
    @Override
    public void exitParameter(TODOLangParser.ParameterContext ctx) {
        String id = "%" + ctx.ID().getText();
        VarType type = typeStack.pop();
        stack.push(new Value(id, type));
    }

    /**
     * Processes parameter list and updates function signature.
     */
    @Override
    public void exitParameterList(TODOLangParser.ParameterListContext ctx) {
        Stack<Value> tempStack = new Stack<>();

        int children = ctx.getChildCount();
        float numArgs = (float) (children * 0.5 + 0.5);
        children = (int) numArgs;

        for (int i = 0; i < children; i++) {
            tempStack.push(stack.pop());
        }

        Value func = stack.pop();

        List<Value> args = new ArrayList<>();
        List<VarType> checkArgs = new ArrayList<>();

        while (!tempStack.isEmpty()) {
            Value checkVal = tempStack.pop();
            args.add(checkVal);
            checkArgs.add(checkVal.type);
            stack.push(checkVal);
        }

        functions.get(func.name).args = checkArgs;
        LLVMGenerator.addFuncParams(args);
    }

    /**
     * Enters function block and processes parameter allocation.
     */
    @Override
    public void enterFunctionBlock(TODOLangParser.FunctionBlockContext ctx) {
        Value arg;
        while (!stack.empty()) {
            arg = stack.pop();
            String name = arg.name.replace("%", "");
            if (variableExists(name)) {
                error(ctx.getStart().getLine(), "Variable was already declared before");
            } else {
                LLVMGenerator.declareVariable(arg.type);
                addVariable(name, new Value("%" + (LLVMGenerator.reg - 1), arg.type));
                LLVMGenerator.assignVal("%" + (LLVMGenerator.reg - 1), arg.name, arg.type);
            }
        }
    }

    /**
     * Processes return statement with type checking.
     */
    @Override
    public void exitReturnStatement(TODOLangParser.ReturnStatementContext ctx) {
        Value val = stack.pop();
        VarType funcType = typeStack.pop();

        if (val.type == VarType.VARIABLE) {
            if (getVarType(val.name) == funcType) {
                LLVMGenerator.ret(getVarType(val.name), loadValue(val));
            } else {
                error(ctx.getStart().getLine(), "Invalid return type");
            }
        } else if (val.type == funcType) {
            LLVMGenerator.ret(funcType, val.name);
        } else {
            error(ctx.getStart().getLine(), "Invalid return type");
        }

        typeStack.push(funcType);
    }

    /**
     * Exits function block and generates return instruction if needed.
     */
    @Override
    public void exitFunctionBlock(TODOLangParser.FunctionBlockContext ctx) {
        VarType funcType = typeStack.pop();
        if (funcType == VarType.VOID) {
            LLVMGenerator.retVoid();
        }
        LLVMGenerator.endFunc();

        if (ctx.returnStatement() != null) {
            if (funcType == VarType.VOID) {
                error(ctx.getStart().getLine(), "Void function cannot have return statement");
            }
        }
    }

    /**
     * Exits function declaration and removes function scope.
     */
    @Override
    public void exitFunctionDeclaration(TODOLangParser.FunctionDeclarationContext ctx) {
        if (!scope.isEmpty()) {
            scope.remove(scope.size() - 1);
        }
    }

    /*
     * ============================================================================
     * BOOLEAN OPERATIONS
     * ============================================================================
     */

    /**
     * Processes boolean operators (AND, OR, XOR).
     */
    @Override
    public void exitAndorxor(TODOLangParser.AndorxorContext ctx) {
        if (ctx.AND() != null) {
            stack.push(new Value("AND", VarType.SYMBOL));
        } else if (ctx.OR() != null) {
            stack.push(new Value("OR", VarType.SYMBOL));
        } else if (ctx.XOR() != null) {
            stack.push(new Value("XOR", VarType.SYMBOL));
        } else {
            error(ctx.getStart().getLine(), "Invalid symbol");
        }
    }

    /**
     * Evaluates boolean expressions with proper operator precedence.
     */
    @Override
    public void exitBooleanExpr(TODOLangParser.BooleanExprContext ctx) {
        int children = ctx.getChildCount();
        if (children > 1) {
            Stack<Value> tmpStack = new Stack<>();
            for (int i = 0; i < children; i++) {
                tmpStack.push(stack.pop());
            }
            stack.push(tmpStack.pop());
            while (!tmpStack.isEmpty()) {
                Value op = tmpStack.pop();
                Value v1 = stack.pop();
                Value v2 = tmpStack.pop();
                if (op.type == VarType.SYMBOL) {
                    switch (op.name) {
                        case "AND":
                            generateBooleanCode(v1, v2, "&&");
                            break;
                        case "OR":
                            generateBooleanCode(v1, v2, "||");
                            break;
                        case "XOR":
                            generateBooleanCode(v1, v2, "^");
                            break;
                        default:
                            error(ctx.getStart().getLine(), "Unknown operator");
                            break;
                    }
                }
            }
        }
    }

    /**
     * Generates LLVM boolean operation instructions.
     */
    private void generateBooleanCode(Value v1, Value v2, String op) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.booleanOperations(op, reg1, reg2);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.BOOL));
    }
}