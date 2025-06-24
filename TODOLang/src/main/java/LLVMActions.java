import org.antlr.v4.runtime.tree.ParseTreeListener;
import org.antlr.v4.runtime.ParserRuleContext;


import java.util.HashMap;
import java.util.List;
import java.util.Stack;
import java.util.ArrayList;

// enum for storing types of variables and variables itself
enum VarType{
    INT,
    DOUBLE,
    FLOAT32,
    BOOL,
    STRING,
    UNKNOWN,
    SYMBOL,
    VARIABLE,
    VOID
}

// class used for storing
class Value{
    // value or name of variable
    public String name;
    //  type of value
    public VarType type;
    //  length of array, -1 if not an array
    public int length;
    //  init
    public Value(String name, VarType type){
        this.name = name;
        this.type = type;
        this.length = -1;   //  This means variable is not an array
    }

    public String structName = null;

    //  init with length
    public Value(String name, VarType type, int length){
        this.name = name;
        this.type = type;
        this.length = length;
    }
}

class functionValue{
    // type of function
    public VarType type;
    // List of args (list of types)
    public List<VarType> args;
    //  init
    public functionValue(VarType type, List<VarType> args){
        this.type = type;
        this.args = args;
    }
}

public class LLVMActions extends TODOLangBaseListener implements ParseTreeListener {

    // Definicje klas: nazwa → lista typów pól
    HashMap<String, List<VarType>> classFieldTypes = new HashMap<>();
    HashMap<String, List<String>> classFieldNames = new HashMap<>();

    // Definicje metod klas: "ClassName.method" → functionValue
    HashMap<String, functionValue> classMethods = new HashMap<>();

    String currentClassName = null;
    boolean insideClassMethod = false;

    // Mapa przechowująca definicje struktur (nazwa -> lista typów pól)
    HashMap<String, List<VarType>> structDefs = new HashMap<>();
    HashMap<String, List<String>> structFieldNames = new HashMap<>();

    //  Handles scopes
    List<HashMap<String, Value>> scope = new ArrayList<>();

    //  Stack for values
    Stack<Value> stack = new Stack<>();
    //  Stack for types
    Stack<VarType> typeStack = new Stack<>();

    //  Hashmap for declared functions (key is name of function, value is functionValue
    HashMap<String, functionValue> functions = new HashMap<>();


    //  VARIABLES HANDLING (REFACTOR)

    public void addVariable(String name, Value value) {
        //  Add variable to the last hashmap in scope
        scope.get(scope.size() - 1).put(name, value);
    }

    //  Helper method to check variable register
    public String getVarRegister(String varName) {
        //  Check if variable was declared before
        if (variableExists(varName)) {
            //  Go through scopes and get register
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    String reg = scope.get(i).get(varName).name;
                    return reg;
                }
            }
        }else {
            error(0, "Variable " + varName + " was not declared");
            return "null";
        }
        return "null";
    }

    //  Helper method to get variable type
    public VarType getVarType(String varName) { // TODO
        //  Check if variable was declared before
        if (variableExists(varName)) {
            //  Go through scopes and get type
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    VarType type = scope.get(i).get(varName).type;
                    return type;
                }
            }
        }else {
            error(0, "Variable " + varName + " was not declared");
        }
        //
        return VarType.UNKNOWN;
    }

    public void setVarLength(String varName, int length) {
        //  Check if variable was declared before
        if (variableExists(varName)) {
            //  Go through scopes and get register
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    scope.get(i).get(varName).length = length;
                }
            }
        }else {
            error(0, "Variable " + varName + " was not declared");
        }
    }


    // Prepares value (number, reg and variable)
    private String loadValue(Value value) {
        if (isVariable(value)) {
            LLVMGenerator.loadVariable(getVarRegister(value.name), getVarType(value.name));
            return "%" + (LLVMGenerator.reg-1);
        }
        return value.name;
    }

    public boolean variableExists(String variableName) {
        // Check if variable was declared before, starting from the most recent scope.
        for (int i = scope.size() - 1; i >= 0; i--) {
            if (scope.get(i).containsKey(variableName)) {
                return true;
            }
        }
        // If variable was not declared, return false.
        return false;
    }

    public boolean variableExistsInScope(String varName) {
        return scope.get(scope.size() - 1).containsKey(varName);
    }

    public int getStructFieldIndex(String structName, String fieldName) {
        // najpierw szukamy w "czysto-strukturalnych" definicjach...
        List<String> fields = structFieldNames.get(structName);
        // ...jeśli nie ma, to sprawdzamy definicje klas
        if (fields == null && classFieldNames.containsKey(structName)) {
            fields = classFieldNames.get(structName);
        }
        if (fields == null) {
            System.err.println(">> [DEBUG] Nie znaleziono struktury: " + structName);
            System.err.println(">> [DEBUG] structDefs: " + structDefs.keySet());
            System.err.println(">> [DEBUG] classFieldNames: " + classFieldNames.keySet());
            error(0, "Struktura '" + structName + "' nie została zdefiniowana");
            return -1;
        }
        for (int i = 0; i < fields.size(); i++) {
            if (fields.get(i).equals(fieldName)) {
                return i;
            }
        }
        error(0, "Pole '" + fieldName + "' nie istnieje w strukturze '" + structName + "'");
        return -1;
    }

    public Value getVariable(String varName) {
        for (int i = scope.size() - 1; i >= 0; i--) {
            if (scope.get(i).containsKey(varName)) {
                return scope.get(i).get(varName);
            }
        }
        error(0, "Zmienna '" + varName + "' nie została zadeklarowana");
        return null;
    }

    // CODE TO HANDLE TYPE CHECKING OF TWO VALUES
    // method used to check types of two values (used in arithmetic)
    // returns normal Vartype if two values are the same
    // returns Vartype UNKNOWN if they are different (no promotion)

    // Resolve actual types, handling variable lookups (for 2 values)
    public VarType checkTypes(Value v1, Value v2) {

        VarType resolvedType1 = resolveType(v1);
        VarType resolvedType2 = resolveType(v2);

        // Return the type if they are the same, otherwise UNKNOWN (no promotion)
        if (resolvedType1 == resolvedType2 && resolvedType1 != VarType.UNKNOWN) {
            return resolvedType1;
        } else {
            return VarType.UNKNOWN;
        }
    }

    //  Resolves the actual type of a value, handling variable lookups
    private VarType resolveType(Value value) {
        if (value.type != VarType.VARIABLE) {
            return value.type;
        }

        // Handle variable lookup, with null safety
        VarType variableType = getVarType(value.name);
        return variableType != null ? variableType : VarType.UNKNOWN;
    }

    //  Helper method to check if a Value object represents a VARIABLE
    public boolean isVariable(Value value) {
        return value.type == VarType.VARIABLE;
    }

    // END OF VARIABLES HANDLING



    public void createFunctionEntry(String functionName, VarType type, List<VarType> args) {
        functions.put(functionName, new functionValue(type, args));
    }

    public boolean functionExists(String functionName) {
        return functions.containsKey(functionName);
    }

    public List<VarType> getFunctionArgs(String functionName) { return functions.get(functionName).args; }

    public VarType getFunctionType(String functionName) { return functions.get(functionName).type; }

    //  ARRAY HANDLING
    //  Adds values to list (for array)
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

    public int getArrayLength(String varName) {
        //  Check if variable was declared before
        if (variableExists(varName)) {
            //  Go through scopes and get register
            for (int i = scope.size() - 1; i >= 0; i--) {
                if (scope.get(i).containsKey(varName)) {
                    int arrLength = scope.get(i).get(varName).length;
                    return arrLength;
                }
            }
        }else {
            error(0, "Variable " + varName + " was not declared");
            return -1;
        }
        return -1;
    }

    public void loadArrayIndex(String id, String size, String index, VarType type) {
        LLVMGenerator.getPointerToArrayElement(id, size, index, type);
        LLVMGenerator.loadVariable("%" + (LLVMGenerator.reg - 1), type);
    }

    //  END OF ARRAY HANDLING

    //  OVERRIDES

    @Override
    public void enterProgram(TODOLangParser.ProgramContext ctx) {
        //  Create global scope
        scope.add(new HashMap<String, Value>());
    }

    @Override
    public void exitProgram(TODOLangParser.ProgramContext ctx) {
        System.err.println(">> [DEBUG] KONIEC PROGRAMU – liczba statementów: " + ctx.statement().size());
        //  End global scope
        if (!scope.isEmpty()) {
            scope.remove(scope.size() - 1);
        }

        System.out.println( LLVMGenerator.generate() );
    }

    @Override
    public void enterBlock(TODOLangParser.BlockContext ctx) {
        //  Create local scope
        scope.add(new HashMap<String, Value>());
    }

    @Override
    public void exitBlock(TODOLangParser.BlockContext ctx) {
        //  End local scope
        if (!scope.isEmpty()) {
            scope.remove(scope.size() - 1);
        }
    }

    //  Handles errors
    void error(int line, String msg){
        System.err.println("Error, line"+line+", "+msg);
        System.exit(1);
    }

    // Pushes detected type of variable to the typeStack for later use.
    @Override
    public void exitType(TODOLangParser.TypeContext ctx){
        if (ctx.INTEGER_TYPE() != null){
            typeStack.push(VarType.INT);
        } else if (ctx.BOOL_TYPE() != null){
            typeStack.push(VarType.BOOL);
        } else if (ctx.DOUBLE_TYPE() != null){
            typeStack.push(VarType.DOUBLE);
        } else if (ctx.VOID_TYPE() != null){
            typeStack.push(VarType.VOID);
        } else if (ctx.FLOAT32_TYPE() != null){
            typeStack.push(VarType.FLOAT32);
        } else if (ctx.STRING_TYPE() != null){
            typeStack.push(VarType.STRING);
        } else if (ctx.ID() != null) {
            String typeName = ctx.ID().getText();
            if (structDefs.containsKey(typeName) || classFieldNames.containsKey(typeName)) {
                typeStack.push(null);  // typ zdefiniowany poprawnie
            } else {
                error(ctx.getStart().getLine(), "Unknown type: " + typeName);
            }
        } else {
            error(ctx.getStart().getLine(), "incorrect type");
        }
    }

    /**
     * Handles the primary node, which can be a number, a real number, true, false, null, or an ID.
     * Pushes the detected value to the stack.
     */
    @Override
    public void exitPrimary(TODOLangParser.PrimaryContext ctx) {
        if (ctx.arrayAccess() != null || ctx.getChildCount() != 1 || ctx.functionCall() != null || ctx.structAccess() != null) {
            return; // No action needed for array access, multiple children, or function calls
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

    @Override
    public void exitArrayAccess(TODOLangParser.ArrayAccessContext ctx) {
        String id = ctx.ID().getText();
        String index = ctx.NUMBER().getText();

        if (variableExists(id)) {
            stack.push(new Value(id, VarType.VARIABLE, Integer.parseInt(index)));
        }else {
            error(ctx.getStart().getLine(), "Array " + id + " is not declared");
        }
    }

    /**
     * Handles assignment procedures for variables and array elements.
     * @param ctx The context of the assignment in the parse tree.
     */
    @Override
    public void exitAssignment(TODOLangParser.AssignmentContext ctx) {
        if (ctx.structAccess() != null) {
            Value value = stack.pop();
            String varName = ctx.structAccess().ID(0).getText();
            String fieldName = ctx.structAccess().ID(1).getText();

            if (!variableExists(varName)) {
                error(ctx.getStart().getLine(), "Zmienna " + varName + " nie istnieje");
                return;
            }

            Value structVar = getVariable(varName);
            if (structVar.structName == null) {
                error(ctx.getStart().getLine(), "Zmienna " + varName + " nie jest strukturą");
                return;
            }

            int fieldIndex = getStructFieldIndex(structVar.structName, fieldName);
            VarType fieldType = structDefs.get(structVar.structName).get(fieldIndex);

            if (value.type != fieldType) {
                error(ctx.getStart().getLine(), "Niepoprawny typ przypisania do pola struktury");
                return;
            }

            LLVMGenerator.getPointerToStructField(structVar.name, structVar.structName, fieldIndex);
            String ptr = "%" + (LLVMGenerator.reg - 1);

            // Jeśli przypisujemy zmienną, załaduj jej wartość
            if (value.type == VarType.VARIABLE) {
                String valueReg = loadValue(value);  // To wykona load
                LLVMGenerator.assignVal(ptr, valueReg, fieldType);
            } else {
                LLVMGenerator.assignVal(ptr, value.name, fieldType);
            }
            return;
        }

        // Handle array access assignment
        if (ctx.arrayAccess() != null) {
            // Assignment to array element without variable name
            if (ctx.ID() == null) {
                Value value = stack.pop();
                Value targetArray = stack.pop();
                String targetId = getVarRegister(targetArray.name);
                String targetSize = Integer.toString(getArrayLength(targetArray.name));
                String targetIndex = Integer.toString(targetArray.length);

                // Ensure types match before assignment
                if (getVarType(targetArray.name) == value.type) {
                    LLVMGenerator.getPointerToArrayElement(targetId, targetSize, targetIndex, value.type);
                    LLVMGenerator.assignVal("%" + (LLVMGenerator.reg - 1), value.name, value.type);
                } else if (value.type == VarType.VARIABLE && getVarType(value.name) == getVarType(targetArray.name)) {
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
            } else {
                // Assignment from array element to a variable
                String varName = ctx.ID().getText();
                Value arrayValue = stack.pop();
                String arrayId = getVarRegister(arrayValue.name);
                String arraySize = Integer.toString(getArrayLength(arrayValue.name));
                String arrayIndex = Integer.toString(arrayValue.length);

                // Ensure type compatibility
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
        } else {
            // Handle variable assignment
            String varName = ctx.ID().getText();
            if (variableExists(varName)) {
                Value value = stack.pop();
                VarType varType = getVarType(varName);

                // Match types for assignment
                if (value.type == varType) {
                    if (value.type == VarType.STRING) {
                        setVarLength(varName, value.length);
                        LLVMGenerator.initializeStringBuffer(getVarRegister(varName), value.name, value.length);
                    } else {
                        LLVMGenerator.assignVal(getVarRegister(varName), value.name, varType);
                    }
                } else if (value.type == VarType.VARIABLE) {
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
                } else {
                    error(ctx.getStart().getLine(), "Cannot assign " + value.type + " to " + varType);
                }
            } else {
                error(ctx.getStart().getLine(), "Variable " + varName + " is not declared");
            }
        }
    }

    // Handles declaration procedure
    @Override
    public void exitDeclaration(TODOLangParser.DeclarationContext ctx) {
        VarType declaredType = typeStack.pop();
        String variableName = ctx.ID().getText();

        if (scope.size() == 1) { // Global variable declaration
            if (!variableExists(variableName)) { // Check if variable is already declared

                if (ctx.NUMBER() != null) {
                    int numValues = Integer.parseInt(ctx.NUMBER().getText());
                    if (numValues <= 0) {
                        error(ctx.getStart().getLine(), "Invalid declared num of values in array");
                        return;
                    }

                    ArrayList<String> arrayArgs = new ArrayList<>();
                    // This means we have array declaration
                    // Check if there is assignment in declaration
                    if (ctx.arrayInitializer() != null) {
                        // This means we have array declaration with assignment
                        // Check if number of declared values in array is the same as stack size
                        if (stack.size() == numValues) {
                            populateArrayArgs(arrayArgs, declaredType, ctx, stack);
                            addVariable(variableName, new Value("@" + variableName, declaredType, numValues));
                            LLVMGenerator.declareGlobalArrayVariable("@" + variableName, declaredType, ctx.NUMBER().getText(), arrayArgs);
                        } else {
                            error(ctx.getStart().getLine(), "Incorrect number of values in array");
                        }
                    } else {
                        // This means we have array declaration without assignment
                        // Just create array with zeros.
                        addVariable(variableName, new Value("@" + variableName, declaredType, numValues));
                        LLVMGenerator.declareGlobalArrayVariable("@" + variableName, declaredType, ctx.NUMBER().getText(), arrayArgs);
                    }
                } else {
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
                            case INT -> "0";
                            case DOUBLE -> "0.0";
                            case BOOL -> "0";
                            default -> throw new IllegalStateException("Unknown type: " + declaredType);
                        };
                        LLVMGenerator.declareGlobalVariable("@" + variableName, declaredType, defaultValue);
                    }
                }

            }
        } else { // Local variable declaration
            if (!variableExistsInScope(variableName)) {

                if (declaredType == null && structDefs.containsKey(ctx.type().getText())) {
                    String structName = ctx.type().getText();
                    LLVMGenerator.declareStructVariable(structName);
                    String register = "%" + (LLVMGenerator.reg - 1);
                    Value v = new Value(register, VarType.VARIABLE);
                    v.structName = structName;
                    addVariable(variableName, v);
                    return;
                }

                if (ctx.NUMBER() != null) {
                    int numValues = Integer.parseInt(ctx.NUMBER().getText());
                    if (numValues <= 0) {
                        error(ctx.getStart().getLine(), "Invalid declared num of values in array");
                        return;
                    }

                    ArrayList<String> arrayArgs = new ArrayList<>();
                    // This means we have array declaration
                    LLVMGenerator.declareLocalArrayVariable(declaredType, ctx.NUMBER().getText());
                    String register = "%" + (LLVMGenerator.reg - 1);
                    addVariable(variableName, new Value(register, declaredType, numValues));
                    String tmpRegister;

                    // Check if there is assignment in declaration
                    if (ctx.arrayInitializer() != null) {
                        // This means we have array declaration with assignment
                        // Check if number of declared values in array is the same as stack size
                        if (stack.size() == numValues) {
                            populateArrayArgs(arrayArgs, declaredType, ctx, stack);
                            //  getelement and store cycle to fill array
                            for (int i = 0; i < arrayArgs.size(); i++) {
                                LLVMGenerator.getPointerToArrayElement(register, ctx.NUMBER().getText(), String.valueOf(i), declaredType);
                                tmpRegister = "%" + (LLVMGenerator.reg - 1);
                                LLVMGenerator.assignVal(tmpRegister, arrayArgs.get(i), declaredType);
                            }
                        } else {
                            error(ctx.getStart().getLine(), "Incorrect number of values in array");
                        }
                    }
                } else {
                    if (declaredType == VarType.STRING){
                        int length = 0;
                        String literal = "";

                        LLVMGenerator.declareString();
                        String register = "%" + (LLVMGenerator.reg - 1);
                        //  there is only declaration NO ASSIGNMENT
                        if (ctx.expression() == null) {
                            LLVMGenerator.declareStringLiteral("", length);
                            literal = "@.str."+(LLVMGenerator.header_reg-1);
                            //  Add string to scope
                            addVariable(variableName, new Value(register, declaredType, length));
                            //  Initialize string buffor
                            LLVMGenerator.initializeStringBuffer(register, literal, length);
                        }else {
                            //  there is assignment
                            if (stack.size() == 3) {
                                //  this means we probably have string concatenation

                            }
                            else if (stack.size() > 3) {
                                error(ctx.getStart().getLine(), "Invalid number of arguments for string concatenation");
                            }

                            Value value = stack.pop();
                            if (value.type == VarType.STRING) {
                                literal = "@.str."+(LLVMGenerator.header_reg-1);
                                length = value.length;
                                //  Add string to scope
                                addVariable(variableName, new Value(register, declaredType, length));
                                //  Initialize string buffor
                                LLVMGenerator.initializeStringBuffer(register, literal, length);

                            } else if (value.type == VarType.VARIABLE && getVarType(value.name) == VarType.STRING) {
                                //  We can just copy entire buffer
                                LLVMGenerator.copyStringBuffer(getVarRegister(value.name), register);
                                //  change length
                                length = getArrayLength(value.name);
                                //  Add string to scope
                                addVariable(variableName, new Value(register, declaredType, length));
                            }
                            else {
                                error(ctx.getStart().getLine(), "Type mismatch in string assignment");
                            }
                        }

                    }else {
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
                }
            } else {
                error(ctx.getStart().getLine(), "Variable already declared in this scope");
            }
        }
    }


    // Handles unary operations such as negation and logical NOT
    @Override
    public void exitUnary(TODOLangParser.UnaryContext ctx) {
        // Check for unary minus operation
        if (ctx.MINUS() != null) {
            Value value = stack.pop();
            handleUnaryMinus(value);
        }
        // Check for logical NOT operation
        else if (ctx.NOT() != null) {
            Value value = stack.pop();
            handleLogicalNot(value);
        }
    }

    private void handleUnaryMinus(Value value) {
        if (value.type == VarType.INT || value.type == VarType.DOUBLE) {
            handleNumericNegation(value);
        } else if (value.type == VarType.VARIABLE) {
            handleVariableNegation(value);
        }
    }

    private void handleNumericNegation(Value value) {
        if (value.name.startsWith("%")) {
            LLVMGenerator.negVal(value.name, value.type);
            stack.push(new Value("%" + (LLVMGenerator.reg - 1), value.type));
        } else {
            value.name = "-" + value.name;
            stack.push(value);
        }
    }

    private void handleVariableNegation(Value value) {
        String variableName = value.name;
        String register;
        LLVMGenerator.negVal(loadValue(value), getVarType(variableName));
        register = "%" + (LLVMGenerator.reg - 1);
        LLVMGenerator.assignVal(getVarRegister(variableName), register, getVarType(variableName));
        stack.push(value);
    }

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

    // Handles type casts of variables
    @Override
    public void exitTypeCast(TODOLangParser.TypeCastContext ctx) {
        // Pop type from typeStack
        VarType targetType = typeStack.pop();
        // Pop value from stack
        Value value = stack.pop();

        // Check if value is a variable
        if (value.type == VarType.VARIABLE) {
            VarType sourceType = getVarType(value.name);    //REFACTOR

            if (sourceType == VarType.DOUBLE && targetType == VarType.INT) {   //  CHANGE ALL F64 TO DOUBLE
                // Load double variable and cast to int
                LLVMGenerator.fptosi(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
            } else if (sourceType == VarType.INT && targetType == VarType.DOUBLE) {
                // Load int variable and cast to double
                LLVMGenerator.sitofp(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.DOUBLE));
            } else if (sourceType == VarType.BOOL && targetType == VarType.INT) {
                // Load bool variable and cast to int
                LLVMGenerator.zext_bool_to_int(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
            } else if (sourceType == VarType.BOOL && targetType == VarType.DOUBLE) {
                // Load bool variable and cast to double
                LLVMGenerator.zext_bool_to_double(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.DOUBLE));
            } else if (sourceType == VarType.DOUBLE && targetType == VarType.FLOAT32) {
                LLVMGenerator.fptrunc(loadValue(value));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.FLOAT32));
            }
        } else {
            error(ctx.getStart().getLine(), "Cannot cast this value");
        }
    }

    @Override
    public void exitPrintStatement(TODOLangParser.PrintStatementContext ctx) {
        if (ctx.structAccess() != null) {
            String varName   = ctx.structAccess().ID(0).getText();
            String fieldName = ctx.structAccess().ID(1).getText();

            if (!variableExists(varName)) {
                error(ctx.getStart().getLine(), "Zmienna " + varName + " nie istnieje");
                return;
            }
            Value structVar = getVariable(varName);
            if (structVar.structName == null) {
                error(ctx.getStart().getLine(), "Zmienna " + varName + " nie jest strukturą");
                return;
            }

            int fieldIndex = getStructFieldIndex(structVar.structName, fieldName);
            VarType fieldType = structDefs.get(structVar.structName).get(fieldIndex);

            //  ➡️ getelementptr => ptr
            LLVMGenerator.getPointerToStructField(structVar.name, structVar.structName, fieldIndex);
            String ptr = "%" + (LLVMGenerator.reg - 1);

            //  ➡️ bezpośrednio printfVal(ptr, type), on zrobi load ptr
            LLVMGenerator.printfVal(ptr, fieldType);
            return;
        }

        if (ctx.arrayAccess() != null) {
            Value arrayValue = stack.pop();
            if (variableExists(arrayValue.name)) {
                String id = getVarRegister(arrayValue.name);
                String size = Integer.toString(getArrayLength(arrayValue.name));
                String index = Integer.toString(arrayValue.length);

                LLVMGenerator.getPointerToArrayElement(id, size, index, getVarType(arrayValue.name));
                LLVMGenerator.printfVal("%" + (LLVMGenerator.reg - 1), getVarType(arrayValue.name));
            }else {
                error(ctx.getStart().getLine(), "Array " + arrayValue.name + " is not declared");
            }

        }else {
            String variableName = ctx.ID().getText();

            if (variableExists(variableName)) {
                // Check if variable is an array
                if (getArrayLength(variableName) != -1 && getVarType(variableName) != VarType.STRING) {
                    String id = getVarRegister(variableName);
                    // loop for all elements in the array
                    for (int i = 0; i < getArrayLength(variableName); i++) {
                        //  Repeat cycle -> load array element -> print -> space -> next element
                        LLVMGenerator.getPointerToArrayElement(id, Integer.toString(getArrayLength(variableName)), Integer.toString(i), getVarType(variableName));
                        LLVMGenerator.printfVal("%" + (LLVMGenerator.reg - 1), getVarType(variableName));
                        //LLVMGenerator.printSpace();
                    }
                } else {
                    VarType variableType = getVarType(variableName);
                    LLVMGenerator.printfVal(getVarRegister(variableName), variableType);
                }

            } else {
                error(ctx.getStart().getLine(), "Variable " + variableName + " is not declared");
            }
        }

    }

    @Override
    public void exitReadStatement(TODOLangParser.ReadStatementContext ctx) {
        if (ctx.arrayAccess() != null) {

            Value arrayValue = stack.pop();
            if (variableExists(arrayValue.name)) {
                String id = getVarRegister(arrayValue.name);
                String size = Integer.toString(getArrayLength(arrayValue.name));
                String index = Integer.toString(arrayValue.length);
                if (getArrayLength(arrayValue.name) < arrayValue.length) {
                    error(ctx.getStart().getLine(), "Array out of bounds.");
                }
                LLVMGenerator.getPointerToArrayElement(id, size, index, getVarType(arrayValue.name));
                LLVMGenerator.scanfVar("%" + (LLVMGenerator.reg - 1), getVarType(arrayValue.name));
            }else {
                error(ctx.getStart().getLine(), "Array " + arrayValue.name + " is not declared");
            }
        }else {
            String variableName = ctx.ID().getText();

            if (variableExists(variableName)) {
                VarType variableType = getVarType(variableName);
                LLVMGenerator.scanfVar(getVarRegister(variableName), variableType);
            } else {
                error(ctx.getStart().getLine(), "Variable " + variableName + " is not declared");
            }
        }

    }

    @Override
    public void exitAddsub(TODOLangParser.AddsubContext ctx){
        // Check for symbol in ctx
        if(ctx.PLUS() != null){
            // Push symbol to stack
            stack.push(new Value("+", VarType.SYMBOL));
        }else if(ctx.MINUS() != null){
            stack.push(new Value("-", VarType.SYMBOL));
        }else{
            error(ctx.getStart().getLine(), "Invalid symbol");
        }
    }

    @Override
    public void exitMuldiv(TODOLangParser.MuldivContext ctx){
        // Check for symbol in ctx
        if(ctx.MUL() != null){
            // Push symbol to stack
            stack.push(new Value("*", VarType.SYMBOL));
        }else if(ctx.DIV() != null){
            stack.push(new Value("/", VarType.SYMBOL));
        }else{
            error(ctx.getStart().getLine(), "Invalid symbol");
        }
    }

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

    // Refactored method to handle addition operations
    private void performAdd(Value v1, Value v2, TODOLangParser.TermContext ctx) {
        switch(checkTypes(v1, v2)){
            case INT -> generateAddCode(v1, v2, VarType.INT);
            case DOUBLE -> generateAddCode(v1, v2, VarType.DOUBLE);
            case FLOAT32 -> generateAddCode(v1, v2, VarType.FLOAT32);
            case STRING -> generateAddCode(v1, v2, VarType.STRING);
            default -> error(ctx.getStart().getLine(), "Invalid types for addition");
        }
    }

    private void generateAddCode(Value v1, Value v2, VarType type){
        if (type == VarType.STRING) {
            return;
        }
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.addVal(reg1, reg2, type);
        stack.push(new Value("%"+(LLVMGenerator.reg-1), type));
    }

    //REFACTOR
    private void performSub(Value v1, Value v2, TODOLangParser.TermContext ctx) {
        switch(checkTypes(v1, v2)){
            case INT -> generateSubCode(v1, v2, VarType.INT);
            case DOUBLE -> generateSubCode(v1, v2, VarType.DOUBLE);
            case FLOAT32 -> generateAddCode(v1, v2, VarType.FLOAT32);
            default -> error(ctx.getStart().getLine(), "Invalid types for subtraction");
        }
    }

    private void generateSubCode(Value v1, Value v2, VarType type){
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.subVal(reg1, reg2, type);
        stack.push(new Value("%"+(LLVMGenerator.reg-1), type));
    }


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

    private void performMultiplication(Value v1, Value v2, TODOLangParser.FactorContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                generateMultiplicationCode(v1, v2, VarType.INT);
                break;
            case DOUBLE:
                generateMultiplicationCode(v1, v2, VarType.DOUBLE);
                break;
            case FLOAT32:
                generateAddCode(v1, v2, VarType.FLOAT32);
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid types for multiplication");
                break;
        }
    }

    private void performDivision(Value v1, Value v2, TODOLangParser.FactorContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                generateDivisionCode(v1, v2, VarType.INT);
                break;
            case DOUBLE:
                generateDivisionCode(v1, v2, VarType.DOUBLE);
                break;
            case FLOAT32:
                generateAddCode(v1, v2, VarType.FLOAT32);
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid types for division");
                break;
        }
    }

    private void generateMultiplicationCode(Value v1, Value v2, VarType type) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.multVal(reg1, reg2, type);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), type));
    }

    private void generateDivisionCode(Value v1, Value v2, VarType type) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.divVal(reg1, reg2, type);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), type));
    }

    @Override
    public void enterComparison(TODOLangParser.ComparisonContext ctx) {
        if(ctx.getChildCount() > 1){
            if (ctx.GREATER() != null) {
                stack.push(new Value(">", VarType.SYMBOL));
            } else if(ctx.GREATER_EQUAL() != null){
                stack.push(new Value(">=", VarType.SYMBOL));
            } else if(ctx.LESS() != null){
                stack.push(new Value("<", VarType.SYMBOL));
            } else if(ctx.LESS_EQUAL() != null){
                stack.push(new Value("<=", VarType.SYMBOL));
            } else if(ctx.EQUAL() != null){
                stack.push(new Value("==", VarType.SYMBOL));
            } else if(ctx.NOT_EQUAL() != null){
                stack.push(new Value("!=", VarType.SYMBOL));
            } else {
                error(ctx.getStart().getLine(), "Invalid comparison operator");
            }
        }
    }

    @Override
    public void exitComparison(TODOLangParser.ComparisonContext ctx) {
        int numChildren = ctx.getChildCount();
        if(numChildren > 1){
            Stack<Value> tempStack = new Stack<>();

            for (int i = 0; i < numChildren; i++) {
                tempStack.push(stack.pop());
            }
            Value operator = tempStack.pop();
            Value v1 = tempStack.pop();
            Value v2 = tempStack.pop();

            if(operator.type == VarType.SYMBOL){
                performComparison(v1, v2, operator, ctx);
            }else {
                error(ctx.getStart().getLine(), "Expected an operator");
            }

        }
    }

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

    // IFS
    @Override
    public void enterConditional(TODOLangParser.ConditionalContext ctx) {
        // Check number of children
        //  1: if (push "if" to stack)
        //  2: if (push "else" to stack)
        if (ctx.getChildCount() == 1) {
            stack.push(new Value("if", VarType.SYMBOL));
        } else if (ctx.getChildCount() == 2) {
            stack.push(new Value("if-else", VarType.SYMBOL));
        } else {
            error(ctx.getStart().getLine(), "Invalid number of children (problem with if statement)");
        }
    }

    @Override
    public void exitConditional(TODOLangParser.ConditionalContext ctx) {
        // Start end section of if conditional
        LLVMGenerator.startSection("end");
    }

    @Override
    public void exitCondition(TODOLangParser.ConditionContext ctx) {
        // Pop compare register from stack
        Value compare = stack.pop();
        // Pop condition register from stack
        Value condition = stack.pop();
        // Check for if or if-else and generate br code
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

    @Override
    public void enterIfBlock(TODOLangParser.IfBlockContext ctx) {
        // Start if section of if conditional
        LLVMGenerator.startSection("true");
    }

    @Override
    public void exitIfBlock(TODOLangParser.IfBlockContext ctx) {
        // End if section of if conditional
        LLVMGenerator.breakSection("end");
    }

    @Override
    public void enterElseBlock(TODOLangParser.ElseBlockContext ctx) {
        // Start else section of if conditional
        LLVMGenerator.startSection("false");
    }

    @Override
    public void exitElseBlock(TODOLangParser.ElseBlockContext ctx) {
        // End else section of if conditional
        LLVMGenerator.breakSection("end");
    }

    // FORS (might require changes)
    @Override
    public void enterLoop(TODOLangParser.LoopContext ctx) {
        //  Alloc counter
        LLVMGenerator.declareVariable(VarType.INT);
        //  Initialize counter to 0
        String reg = "%"+(LLVMGenerator.reg-1);
        LLVMGenerator.assignVal(reg, "0", VarType.INT);
        //  Push counter to stack
        stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
        //  Add breaker to loop condition
        LLVMGenerator.breakSectionLoop("loop_condition");
    }

    @Override
    public void enterLoopCondition(TODOLangParser.LoopConditionContext ctx) {
        //  Start section
        LLVMGenerator.startSection("loop_condition");
    }

    @Override
    public void exitLoopCondition(TODOLangParser.LoopConditionContext ctx) {
        // Pop value from the expression
        Value value = stack.pop();
        // Get counter (pushed in enterLoop)
        Value counter = stack.peek(); // Use peek instead of pop to keep it on the stack

        // Check type
        if (value.type == VarType.INT) {
            // Load counter
            LLVMGenerator.loadVariable(counter.name, counter.type);
            //  Compare counter to value
            LLVMGenerator.cmpI32("<", "%"+(LLVMGenerator.reg-1), loadValue(value));
            //  Prepare br llvm
            LLVMGenerator.condBreakLoop("%"+(LLVMGenerator.reg-1));
            // No need to push counter back since we peeked instead of popped
        } else {
            error(ctx.getStart().getLine(), "Invalid type for loop condition");
        }
    }

    @Override
    public void enterLoopBlock(TODOLangParser.LoopBlockContext ctx) {
        //  Start loop_body section
        LLVMGenerator.startSection("loop_body");
    }

    @Override
    public void exitLoopBlock(TODOLangParser.LoopBlockContext ctx) {
        //  Get counter (we used peek in exitLoopCondition)
        Value counter = stack.pop();
        //  Counters name i e.g. %1 but our load methods add % before so we need to change that
        //  Load counter
        LLVMGenerator.loadVariable(counter.name, counter.type);
        //  add 1 to counter
        LLVMGenerator.addVal("%"+(LLVMGenerator.reg-1), "1", VarType.INT);
        // store new value in counter
        LLVMGenerator.assignVal(counter.name, "%"+(LLVMGenerator.reg-1), VarType.INT);
        //  break section
        LLVMGenerator.breakSection("loop_condition");
    }

    @Override
    public void exitLoop(TODOLangParser.LoopContext ctx) {
        LLVMGenerator.startSection("loop_exit");
    }

    //  FUNCTION CALL
    @Override
    public void exitArgumentList(TODOLangParser.ArgumentListContext ctx) {
        //  Count expressions from argument list
        //  Get children number from ctx
        int children = ctx.getChildCount();
        //  Filter child count to get num of arguments
        float numArgs = (float) (children * 0.5 + 0.5);
        children = (int) numArgs;
        //  Push num of children to stack
        stack.push(new Value(String.valueOf(children), VarType.INT));
    }

    @Override
    public void exitFunctionCall(TODOLangParser.FunctionCallContext ctx) {
        //  Declare variables
        Value checkVal;
        List<VarType> checkArgs = new ArrayList<>();
        List<Value> args = new ArrayList<>();
        String varReg;

        //  Get id of declared function and add @
        String id = "@"+ctx.ID().getText();

        //  Pop num of arguments from stack
        Value numArgs = stack.pop();
        int children = Integer.parseInt(numArgs.name);

        //  Create tempstack
        Stack<Value> tempStack = new Stack<>();

        //  Push arguments to tempstack
        for (int i = 0; i < children; i++) {
            tempStack.push(stack.pop());
        }

        //  Pop arguments from tempstack to args
        while (!tempStack.isEmpty()) {

            //  Pop value from tempstack
            checkVal = tempStack.pop();

            //  Add type of value to checkargs list
            //checkArgs.add(getVarType(checkVal.name));

            //  Check if value is a variable
            if(checkVal.type == VarType.VARIABLE){

                //  Add type of value to checkargs list
                checkArgs.add(getVarType(checkVal.name));

                //  Load value and get register of var
                varReg = loadValue(checkVal);

                //  Add register to args with type
                args.add(new Value(varReg, getVarType(checkVal.name)));
            }else {
                //  Add type of value to checkargs list
                checkArgs.add(checkVal.type);
                //  Add value to args
                args.add(checkVal);
            }
        }

        //  Check if function was declared before
        if(functionExists(id)){

            //  Check if types of arguments are correct
            if(checkArgs.equals(getFunctionArgs(id))){

                //  Get llvm code
                LLVMGenerator.callFunction(getFunctionType(id), id, args);
                //  Check if function is not void
                if(getFunctionType(id) != VarType.VOID){
                    //  Push return value to stack
                    // This is a critical part of the function call process:
                    // 1. When a function returns a non-void value, it stores the result in a register
                    // 2. We push this register (with its type) onto the stack as a Value object
                    // 3. This Value can then be used in assignments, expressions, etc.
                    // 4. The register name is "%"+(LLVMGenerator.reg-1) because LLVMGenerator.callFunction
                    //    increments the register counter after allocating a register for the return value
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), getFunctionType(id)));
                }
            }
        } else {
            error(ctx.getStart().getLine(), "Function was not declared before");
        }
    }

    //  FUNCTION DECLARATION
    @Override
    public void enterFunctionDeclaration(TODOLangParser.FunctionDeclarationContext ctx) {
        //  **Init new scope
        scope.add(new HashMap<String, Value>());

        //  Get type of function and id and add @
        VarType funcType = VarType.UNKNOWN;
        Object typeToken = null;
        if (ctx.INTEGER_TYPE() != null) typeToken = ctx.INTEGER_TYPE();
        else if (ctx.BOOL_TYPE() != null) typeToken = ctx.BOOL_TYPE();
        else if (ctx.DOUBLE_TYPE() != null) typeToken = ctx.DOUBLE_TYPE();
        else if (ctx.VOID_TYPE() != null) typeToken = ctx.VOID_TYPE();
        if (typeToken != null) {
            switch (typeToken.toString()) {
                case "TODOint":
                    funcType = VarType.INT;
                    break;
                case "TODObool":
                    funcType = VarType.BOOL;
                    break;
                case "TODOdouble":
                    funcType = VarType.DOUBLE;
                    break;
                case "TODOvoid":
                    funcType = VarType.VOID;
                    break;
                default:
                    error(ctx.getStart().getLine(), "Invalid function type");
                    break;
            }
        } else {
            error(ctx.getStart().getLine(), "Invalid function type");
        }
        //  Create id of function
        String id = "@"+ctx.ID().getText();
        //  Check if function was declared before
        if(functionExists(id)){
            error(ctx.getStart().getLine(), "Function was already declared before");
        } else {
            //  Add function to functions list with empty list for now which will be filled later
            createFunctionEntry(id, funcType, new ArrayList<>());
            //  Start of defining function in llvm
            LLVMGenerator.defineFunc(id, funcType);
            //  Add func name to stack
            stack.push(new Value(id, VarType.VARIABLE));

            //  Check if function does not have parameters
            if(ctx.parameterList() == null){
                stack.pop();
                LLVMGenerator.addFuncParams(new ArrayList<>());
            }

            //  Push func type to typestack
            typeStack.push(funcType);
        }
    }


    private Value makeParam(TODOLangParser.TypeContext tc, String paramName) {
        VarType t;
        if      (tc.INTEGER_TYPE() != null)  t = VarType.INT;
        else if (tc.DOUBLE_TYPE()  != null)  t = VarType.DOUBLE;
        else if (tc.BOOL_TYPE()    != null)  t = VarType.BOOL;
        else if (tc.FLOAT32_TYPE() != null)  t = VarType.FLOAT32;
        else if (tc.STRING_TYPE()  != null)  t = VarType.STRING;
        else if (tc.ID() != null && structDefs.containsKey(tc.ID().getText())) {
            t = VarType.VARIABLE;
        } else {
            error(tc.getStart().getLine(), "Unknown type: " + tc.getText());
            return null;
        }

        String reg = "%" + LLVMGenerator.reg++;
        Value val = new Value(reg, t);

        if (t == VarType.VARIABLE) {
            val.structName = tc.ID().getText();
        }

        // dodaj do scope
        scope.get(scope.size() - 1).put(paramName, val);
        return val;
    }

    @Override
    public void exitParameter(TODOLangParser.ParameterContext ctx){
        //  Get id of parameter
        String id = "%"+ctx.ID().getText();
        //  Get type from typestack
        VarType type = typeStack.pop();
        //  Push param to stack
        stack.push(new Value(id, type));
    }

    @Override
    public void exitParameterList(TODOLangParser.ParameterListContext ctx){
        //  Create tempstack
        Stack<Value> tempStack = new Stack<>();

        //  Count num of parameters (children)
        int children = ctx.getChildCount();
        //  Filter children name to get num of parameters
        float numArgs = (float) (children * 0.5 + 0.5);
        children  = (int) numArgs;
        //  Pop values from stack equal to num of children and push to tempstack
        for (int i = 0; i < children; i++) {
            tempStack.push(stack.pop());
        }
        //  Pop function from stack
        Value func = stack.pop();

        //  Create list for function args
        List<Value> args = new ArrayList<>();
        //  Create list for args types
        List<VarType> checkArgs = new ArrayList<>();

        // go through tempstack and add values to args
        while (!tempStack.isEmpty()) {

            //  Pop value from tempstack
            Value checkVal = tempStack.pop();
            //  Add value to args
            args.add(checkVal);
            //  Add type of value to checkargs list
            checkArgs.add(checkVal.type);

            //  Push back checkVal to stack (for later use)
            stack.push(checkVal);
        }

        //  Add args types to function hashmap
        functions.get(func.name).args = checkArgs;

        //  Write args to llvm
        LLVMGenerator.addFuncParams(args);
    }

    @Override
    public void enterFunctionBlock(TODOLangParser.FunctionBlockContext ctx) {
        Value arg;
        //  Pop all values from stack (arguments)
        while (!stack.empty()) {
            //  Get arg from stack
            arg = stack.pop();
            //  Prepare name of var
            String name = arg.name.replace("%", "");
            //  Check if variable was declared before
            if(variableExists(name)){
                //  return error
                error(ctx.getStart().getLine(), "Variable was already declared before");
            }else {
                //  Alloc new var
                LLVMGenerator.declareVariable(arg.type);
                //  Add variable to variables list
                addVariable(name, new Value("%"+(LLVMGenerator.reg-1), arg.type)); //   REFACTOR
                //  Store arg in new variable
                LLVMGenerator.assignVal("%"+(LLVMGenerator.reg-1), arg.name, arg.type);
            }
        }
    }

    @Override
    public void exitReturnStatement(TODOLangParser.ReturnStatementContext ctx){
        //  Pop value from stack
        Value val = stack.pop();
        //  Pop func type from stack
        VarType funcType = typeStack.pop();
        //  Check if val is variable
        if (val.type == VarType.VARIABLE) {
            //  Check if var type is the same as func type
            if (getVarType(val.name) == funcType) {
                //  Load value
                //  Return value
                LLVMGenerator.ret(getVarType(val.name), loadValue(val));
            }else {
                error(ctx.getStart().getLine(), "Invalid return type");
            }

        }else if (val.type == funcType) {   // This is normal value (not variable)
            //  llvm
            LLVMGenerator.ret(funcType, val.name);
        }else {
            error(ctx.getStart().getLine(), "Invalid return type");
        }
        //  Push back type of func to typestack
        typeStack.push(funcType);
    }

    @Override
    public void exitFunctionBlock(TODOLangParser.FunctionBlockContext ctx){
        //  Pop func type from typestack
        VarType funcType = typeStack.pop();
        if(funcType==VarType.VOID){
            LLVMGenerator.retVoid();
        }
        //  Write end of function
        LLVMGenerator.endFunc();

        //  Check for returnStatement if it exists
        if(ctx.returnStatement() != null){
            // If func type is void and return statement exists
            if(funcType == VarType.VOID){
                error(ctx.getStart().getLine(), "Void function cannot have return statement");
            }
        }
    }

    @Override
    public void exitFunctionDeclaration(TODOLangParser.FunctionDeclarationContext ctx){
        //  End local scope
        if (!scope.isEmpty()) {
            scope.remove(scope.size() - 1);
        }
    }


    //  BOOLEAN OPERATIONS

    @Override
    public void exitAndorxor(TODOLangParser.AndorxorContext ctx) {
        // Check for symbol in ctx
        if(ctx.AND() != null){
            // Push symbol to stack
            stack.push(new Value("AND", VarType.SYMBOL));
        }else if(ctx.OR() != null){
            stack.push(new Value("OR", VarType.SYMBOL));
        }else if (ctx.XOR() != null){
            stack.push(new Value("XOR", VarType.SYMBOL));
        } else{
            error(ctx.getStart().getLine(), "Invalid symbol");
        }
    }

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
    private void generateBooleanCode(Value v1, Value v2, String op) {
        String reg1 = loadValue(v1);
        String reg2 = loadValue(v2);
        LLVMGenerator.booleanOperations(op, reg1, reg2);
        stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.BOOL));
    }

    @Override
    public void exitStructDeclaration(TODOLangParser.StructDeclarationContext ctx) {
        String structName = ctx.ID().getText();
        List<VarType> fieldTypes = new ArrayList<>();
        List<String> fieldNames = new ArrayList<>();

        for (TODOLangParser.StructFieldContext field : ctx.structField()) {
            VarType type = typeStack.pop();
            String name = field.ID().getText();
            fieldTypes.add(type);
            fieldNames.add(name);
        }

        structDefs.put(structName, fieldTypes);
        structFieldNames.put(structName, fieldNames);
        LLVMGenerator.defineStruct(structName, fieldTypes);
    }


    @Override
    public void exitStructAccess(TODOLangParser.StructAccessContext ctx) {
        String varName = ctx.ID(0).getText();  // np. p
        String fieldName = ctx.ID(1).getText(); // np. y

        if (!variableExists(varName)) {
            error(ctx.getStart().getLine(), "Zmienna " + varName + " nie istnieje");
            return;
        }

        Value structVar = getVariable(varName);
        if (structVar.structName == null) {
            error(ctx.getStart().getLine(), "Zmienna " + varName + " nie jest strukturą");
            return;
        }

        int fieldIndex = getStructFieldIndex(structVar.structName, fieldName);
        VarType fieldType = structDefs.get(structVar.structName).get(fieldIndex);

        LLVMGenerator.getPointerToStructField(structVar.name, structVar.structName, fieldIndex);
        String fieldPtr = "%" + (LLVMGenerator.reg - 1);
        LLVMGenerator.loadVariable(fieldPtr, fieldType);
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), fieldType));
    }

    @Override
    public void exitClassDeclaration(TODOLangParser.ClassDeclarationContext ctx) {
        String className = ctx.ID().getText();
        System.err.println(">> [DEBUG] Zdefiniowano klasę: " + className);
        System.err.println(">> [DEBUG] structDefs: " + structDefs.keySet());
        System.err.println(">> [DEBUG] classFieldNames: " + classFieldNames.keySet());
        List<VarType> fieldTypes = new ArrayList<>();
        List<String> fieldNames = new ArrayList<>();

        for (var member : ctx.classMember()) {
            if (member instanceof TODOLangParser.ClassFieldContext fieldCtx) {
                // pola klasy
                String fieldName = fieldCtx.ID().getText();
                VarType type = VarType.UNKNOWN;
                TODOLangParser.TypeContext tc = fieldCtx.type();
                if      (tc.INTEGER_TYPE() != null) type = VarType.INT;
                else if (tc.DOUBLE_TYPE()  != null) type = VarType.DOUBLE;
                else if (tc.BOOL_TYPE()    != null) type = VarType.BOOL;
                else if (tc.FLOAT32_TYPE() != null) type = VarType.FLOAT32;
                else if (tc.STRING_TYPE()  != null) type = VarType.STRING;
                else                                 type = VarType.VARIABLE;

                fieldTypes.add(type);
                fieldNames.add(fieldName);
            }

            else if (member instanceof TODOLangParser.ClassMethodContext methodCtx) {
                TODOLangParser.MethodDeclarationContext m = methodCtx.methodDeclaration();

                // nazwa metody
                String methodName = m.ID(0).getText(); // bo tylko jedno ID — nazwa
                String fullMethodName = className + "." + methodName;

                // typy argumentów
                List<VarType> argTypes = new ArrayList<>();
                if (m.parameterList() != null) {
                    for (var param : m.parameterList().parameter()) {
                        TODOLangParser.TypeContext tctx = param.typeSpecifier().type();
                        VarType argType = VarType.UNKNOWN;
                        if      (tctx.INTEGER_TYPE() != null) argType = VarType.INT;
                        else if (tctx.DOUBLE_TYPE()  != null) argType = VarType.DOUBLE;
                        else if (tctx.BOOL_TYPE()    != null) argType = VarType.BOOL;
                        else if (tctx.FLOAT32_TYPE() != null) argType = VarType.FLOAT32;
                        else if (tctx.STRING_TYPE()  != null) argType = VarType.STRING;
                        else                                 argType = VarType.VARIABLE;
                        argTypes.add(argType);
                    }
                }

                // typ zwracany
                VarType returnType = VarType.VOID;
                if      (m.INTEGER_TYPE() != null) returnType = VarType.INT;
                else if (m.DOUBLE_TYPE()  != null) returnType = VarType.DOUBLE;
                else if (m.BOOL_TYPE()    != null) returnType = VarType.BOOL;
                else if (m.FLOAT32_TYPE() != null) returnType = VarType.FLOAT32;
                else if (m.STRING_TYPE()  != null) returnType = VarType.STRING;
                else if (m.VOID_TYPE()    != null) returnType = VarType.VOID;
                else                                returnType = VarType.VARIABLE;

                classMethods.put(fullMethodName, new functionValue(returnType, argTypes));
            }
        }

        classFieldTypes.put(className, fieldTypes);
        classFieldNames.put(className, fieldNames);
        LLVMGenerator.defineStruct(className, fieldTypes);

        structDefs.put(className, new ArrayList<>(fieldTypes));
        structFieldNames.put(className, new ArrayList<>(fieldNames));

        currentClassName = null;
    }



    @Override
    public void exitClassInstantiation(TODOLangParser.ClassInstantiationContext ctx) {
        String className = ctx.ID(0).getText();  // np. Point
        String varName   = ctx.ID(1).getText();  // np. p

        if (!classFieldTypes.containsKey(className)) {
            error(ctx.getStart().getLine(), "Klasa " + className + " nie została zadeklarowana");
            return;
        }

        List<VarType> fieldTypes = classFieldTypes.get(className);

        // Obliczamy rozmiar klasy: liczba pól
        int fieldCount = fieldTypes.size();

        // Generujemy allocę w LLVM
        LLVMGenerator.declareStructVariable(className);  // analogicznie jak dla struktur
        String register = "%" + (LLVMGenerator.reg - 1);

        // Tworzymy i zapisujemy zmienną
        Value v = new Value(register, VarType.VARIABLE);
        v.structName = className;
        addVariable(varName, v);
    }

    @Override
    public void exitFieldAccess(TODOLangParser.FieldAccessContext ctx) {
        String instanceName = ctx.ID(0).getText();  // p
        String fieldName    = ctx.ID(1).getText();  // x

        if (!variableExists(instanceName)) {
            error(ctx.getStart().getLine(), "Zmienna " + instanceName + " nie istnieje");
            return;
        }

        Value object = getVariable(instanceName);

        if (object.structName == null || !classFieldTypes.containsKey(object.structName)) {
            error(ctx.getStart().getLine(), "Zmienna " + instanceName + " nie jest instancją klasy");
            return;
        }

        int fieldIndex = getStructFieldIndex(object.structName, fieldName);
        VarType fieldType = classFieldTypes.get(object.structName).get(fieldIndex);

        // Wygeneruj dostęp do pola
        LLVMGenerator.getPointerToStructField(object.name, object.structName, fieldIndex);
        LLVMGenerator.loadVariable("%" + (LLVMGenerator.reg - 1), fieldType);

        // Wrzuć na stos wartość
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), fieldType));
    }

    @Override
    public void exitMethodCall(TODOLangParser.MethodCallContext ctx) {
        String instanceName = ctx.ID(0).getText();  // p
        String methodName   = ctx.ID(1).getText();  // move

        if (!variableExists(instanceName)) {
            error(ctx.getStart().getLine(), "Zmienna " + instanceName + " nie istnieje");
            return;
        }

        Value object = getVariable(instanceName);
        String className = object.structName;

        if (className == null || !classMethods.containsKey(className + "." + methodName)) {
            error(ctx.getStart().getLine(), "Metoda " + methodName + " nie istnieje w klasie " + className);
            return;
        }

        String fullMethodName = className + "." + methodName;
        functionValue func = classMethods.get(fullMethodName);
        List<VarType> expectedArgTypes = func.args;
        List<Value> args = new ArrayList<>();

        // Załaduj argumenty ze stosu
        if (ctx.argumentList() != null) {
            for (int i = expectedArgTypes.size() - 1; i >= 0; i--) {
                Value arg = stack.pop();
                VarType expected = expectedArgTypes.get(i);
                VarType actual = resolveType(arg);
                if (actual != expected) {
                    error(ctx.getStart().getLine(), "Niezgodność typów argumentów w metodzie " + methodName);
                    return;
                }
                args.add(0, arg);
            }
        }

        // (opcjonalnie) dodaj `this` jako pierwszy argument (jeśli metody klasy go wymagają)
        // args.add(0, object); // jeśli implementujesz this → wtedy metoda musi mieć typ `ptr` jako pierwszy argument

        LLVMGenerator.callFunction(func.type, "@" + fullMethodName, args);

        // Jeśli nie void, wrzuć wynik na stos
        if (func.type != VarType.VOID) {
            stack.push(new Value("%" + (LLVMGenerator.reg - 1), func.type));
        }
    }

    @Override
    public void enterClassDeclaration(TODOLangParser.ClassDeclarationContext ctx) {
        currentClassName = ctx.ID().getText();
    }

    @Override
    public void enterClassMethod(TODOLangParser.ClassMethodContext ctx) {
        scope.add(new HashMap<>());

        // pobierz methodDeclaration
        TODOLangParser.MethodDeclarationContext mctx = ctx.methodDeclaration();

        // rozpoznaj nazwę metody
        String methodName = mctx.ID(0).getText(); // u Ciebie tylko jeden ID: nazwa metody
        String llvmName = "@" + currentClassName + "." + methodName;

        // rozpoznaj typ zwracany
        VarType returnType;
        if      (mctx.INTEGER_TYPE() != null) returnType = VarType.INT;
        else if (mctx.DOUBLE_TYPE()  != null) returnType = VarType.DOUBLE;
        else if (mctx.FLOAT32_TYPE() != null) returnType = VarType.FLOAT32;
        else if (mctx.BOOL_TYPE()    != null) returnType = VarType.BOOL;
        else if (mctx.STRING_TYPE()  != null) returnType = VarType.STRING;
        else if (mctx.VOID_TYPE()    != null) returnType = VarType.VOID;
        else                                   returnType = VarType.VARIABLE;

        // rejestracja funkcji
        createFunctionEntry(llvmName, returnType, new ArrayList<>());
        LLVMGenerator.defineFunc(llvmName, returnType);

        // dodaj this
        Value thisVal = new Value("%0", VarType.VARIABLE);
        thisVal.structName = currentClassName;
        addVariable("this", thisVal);
        insideClassMethod = true;

        stack.push(new Value(llvmName, VarType.VARIABLE));
        typeStack.push(returnType);
    }


    @Override
    public void exitMethodDeclaration(TODOLangParser.MethodDeclarationContext ctx) {
        LLVMGenerator.endFunc();
        // clean up
        typeStack.pop();
        scope.remove(scope.size() - 1);
        insideClassMethod = false;
    }

    private VarType getTypeFromCtx(TODOLangParser.MethodDeclarationContext ctx) {
        if      (ctx.INTEGER_TYPE() != null) return VarType.INT;
        else if (ctx.DOUBLE_TYPE()  != null) return VarType.DOUBLE;
        else if (ctx.FLOAT32_TYPE() != null) return VarType.FLOAT32;
        else if (ctx.BOOL_TYPE()    != null) return VarType.BOOL;
        else if (ctx.STRING_TYPE()  != null) return VarType.STRING;
        else if (ctx.VOID_TYPE()    != null) return VarType.VOID;
        else { // ID zwracający strukturę/klasę
            return VarType.VARIABLE;
        }
    }

    @Override
    public void exitEveryRule(ParserRuleContext ctx) {
        System.err.println(">> exit rule: " + TODOLangParser.ruleNames[ctx.getRuleIndex()]);
    }



//  END OF CLASS
}
