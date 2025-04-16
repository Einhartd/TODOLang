import java.util.HashMap;
import java.util.Stack;


// enum for storing types of variables and variables itself
enum VarType{
    INT,
    DOUBLE,
    BOOL,
    UNKNOWN,
    SYMBOL,
    VARIABLE}

// class used for storing
class Value{
    // value or name of variable
    public String name;
    //  type of value
    public VarType type;
    //  init
    public Value(String name, VarType type){
        this.name = name;
        this.type = type;
    }
}

public class LLVMActions extends TODOLangBaseListener{

    //  Hashmap for variables (only global now) [holds name and type]
    HashMap<String, Value> variables = new HashMap<String, Value>();
    //  Stack for values
    Stack<Value> stack = new Stack<Value>();
    //  Stack for types
    Stack<VarType> typeStack = new Stack<VarType>();


    //  Helper method to check variable register
    public String getVarRegister(String varName) {
        return variables.get(varName).name;
    }

    //  Helper method to get variable type
    public VarType getVarType(String varName) {
        return variables.get(varName).type;
    }

    // Prepares value (number, reg and variable)
    private String loadValue(Value value, String type) {
        if (isVariable(value)) {
            if (type.equals("i32")) {
                LLVMGenerator.load_i32(getVarRegister(value.name));
            } else if (type.equals("double")) {
                LLVMGenerator.load_double(getVarRegister(value.name));
            } else {
                LLVMGenerator.load_bool(getVarRegister(value.name));
            }
            return "%" + (LLVMGenerator.reg - 1);
        }
        return value.name;
    }

    public boolean variableExists(String varName) {
        return variables.containsKey(varName);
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



    //  OVERRIDES


    @Override
    public void exitProgram(TODOLangParser.ProgramContext ctx) {
        System.out.println( LLVMGenerator.generate() );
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
        if (ctx.getChildCount() == 1) {
            Value value;
            // If primary is a number or a real number
            if (ctx.NUMBER() != null) {
                value = new Value(ctx.NUMBER().getText(), VarType.INT);
            } else if (ctx.REAL_NUMBER() != null) {
                value = new Value(ctx.REAL_NUMBER().getText(), VarType.DOUBLE);
            }
            // If primary is a boolean value
            else if (ctx.TRUE() != null) {
                value = new Value("1", VarType.BOOL);
            } else if (ctx.FALSE() != null) {
                value = new Value("0", VarType.BOOL);
            }
            // If primary is null
            else if (ctx.NULL() != null) {
                value = new Value(ctx.NULL().getText(), VarType.UNKNOWN);
            }
            // If primary is a variable
            else if (ctx.ID() != null) {
                String variableName = ctx.ID().getText();
                if (variableExists(variableName)) {
                    value = new Value(variableName, VarType.VARIABLE);
                } else {
                    error(ctx.getStart().getLine(), "Variable " + variableName + " is not declared");
                    return;
                }
            } else {
                error(ctx.getStart().getLine(), "Incorrect primary");
                return;
            }
            stack.push(value);
        } else {
            // If more than 1 child it means there is another expression inside primary.
        }
    }

    //  Handles assignment procedure
    @Override
    public void exitAssignment(TODOLangParser.AssignmentContext ctx){
        String variableName = ctx.ID().getText();
        //Check if variable was declared before (check for key in hashmap)
        if(variableExists(variableName)){
            //  If true then get value from stack and check if it is the same type
            Value value = stack.pop();
            VarType variableType = variables.get(variableName).type;
            if(value.type == variableType){
                //  Generate llvm code (store value)
                switch (variableType){
                    case INT:
                        LLVMGenerator.assign_i32(getVarRegister(variableName), value.name);
                        break;
                    case DOUBLE:
                        LLVMGenerator.assign_double(getVarRegister(variableName), value.name);
                        break;
                    case BOOL:
                        LLVMGenerator.assign_bool(getVarRegister(variableName), value.name);
                        break;
                }
            } else if (value.type == VarType.VARIABLE){
                //  Detect variable type then load it. Remember the number of load register
                String register;
                switch (getVarType(variableName)){
                    case INT:
                        loadValue(value, "i32");
                        register = "%"+ (LLVMGenerator.reg - 1);
                        LLVMGenerator.assign_i32(getVarRegister(variableName), register);
                        break;
                    case DOUBLE:
                        loadValue(value, "double");
                        register = "%"+ (LLVMGenerator.reg - 1);
                        LLVMGenerator.assign_double(getVarRegister(variableName), register);
                        break;
                    case BOOL:
                        loadValue(value, "bool");
                        register = "%"+ (LLVMGenerator.reg - 1);
                        LLVMGenerator.assign_bool(getVarRegister(variableName), register);
                        break;
                }
            } else{
                error(ctx.getStart().getLine(), "incorrect assignment; value is not the same type as variable");
            }

        }else error(ctx.getStart().getLine(), "incorrect assignment; variable was not declared!");
    }


    //  Handles declaration procedure
    @Override
    public void exitDeclaration(TODOLangParser.DeclarationContext ctx){
        // Get type, ID, and check if variable was declared before
        VarType type = typeStack.pop();
        String variableName = ctx.ID().getText();
        if(!variableExists(variableName)){
            // Declare variable in relation to type
            switch(type){
                case DOUBLE:
                    LLVMGenerator.declare_double();
                    break;
                case INT:
                    LLVMGenerator.declare_i32();
                    break;
                case BOOL:
                    LLVMGenerator.declare_bool();
                    break;
            }
            variables.put(variableName, new Value(String.valueOf(LLVMGenerator.reg-1), type));
            // Check if declaration also has assignment (expression)
            if(ctx.expression()!=null){
                Value value = stack.pop();
                // Check if value from stack is variable and assign if necessary
                if(value.type == VarType.VARIABLE){
                    VarType variableType = getVarType(value.name);
                    switch (variableType){
                        case INT:
                            loadValue(value, "i32");
                            LLVMGenerator.assign_i32(getVarRegister(variableName), "%"+(LLVMGenerator.reg-1));
                            break;
                        case DOUBLE:
                            loadValue(value, "double");
                            LLVMGenerator.assign_double(getVarRegister(variableName), "%"+(LLVMGenerator.reg-1));
                            break;
                        case BOOL:
                            loadValue(value, "bool");
                            LLVMGenerator.assign_bool(getVarRegister(variableName), "%"+(LLVMGenerator.reg-1));
                            break;
                    }
                } else {
                    switch (type){
                        case INT:
                            LLVMGenerator.assign_i32(getVarRegister(variableName), value.name);
                            break;
                        case DOUBLE:
                            LLVMGenerator.assign_double(getVarRegister(variableName), value.name);
                            break;
                        case BOOL:
                            LLVMGenerator.assign_bool(getVarRegister(variableName), value.name);
                            break;
                    }
                }
            }
        } else {
            error(ctx.getStart().getLine(), "variable can't be declared!");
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
            if (value.type == VarType.INT) {
                LLVMGenerator.neg_i32(value.name);
            } else if (value.type == VarType.DOUBLE) {
                LLVMGenerator.neg_double(value.name);
            }
            stack.push(new Value("%" + (LLVMGenerator.reg - 1), value.type));
        } else {
            value.name = "-" + value.name;
            stack.push(value);
        }
    }

    private void handleVariableNegation(Value value) {
        String variableName = value.name;
        String register;
        if (getVarType(variableName) == VarType.INT) {
            loadValue(value, "i32");
            register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.neg_i32(register);
            register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.assign_i32(getVarRegister(variableName), register);
            stack.push(value);
        } else if (getVarType(variableName) == VarType.DOUBLE) {
            loadValue(value, "double");
            register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.neg_double(register);
            register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.assign_double(getVarRegister(variableName), register);
            stack.push(value);
        }
    }

    private void handleLogicalNot(Value value) {
        if (value.type == VarType.BOOL) {
            value.name = value.name.equals("true") ? "false" : "true";
            stack.push(value);
        } else if (value.type == VarType.VARIABLE && getVarType(value.name) == VarType.BOOL) {
            String variableName = value.name;
            loadValue(value, "bool");
            String register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.not_bool(register);
            register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.assign_bool(getVarRegister(variableName), register);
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
            VarType sourceType = variables.get(value.name).type;

            if (sourceType == VarType.DOUBLE && targetType == VarType.INT) {
                // Load double variable and cast to int
                loadValue(value, "double");
                LLVMGenerator.fptosi("%" + (LLVMGenerator.reg - 1));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
            } else if (sourceType == VarType.INT && targetType == VarType.DOUBLE) {
                // Load int variable and cast to double
                loadValue(value, "i32");
                LLVMGenerator.sitofp("%" + (LLVMGenerator.reg - 1));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.DOUBLE));
            } else if (sourceType == VarType.BOOL && targetType == VarType.INT) {
                // Load bool variable and cast to int
                loadValue(value, "bool");
                LLVMGenerator.zext_bool_to_int("%" + (LLVMGenerator.reg - 1));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
            } else if (sourceType == VarType.BOOL && targetType == VarType.DOUBLE) {
                // Load bool variable and cast to double
                loadValue(value, "bool");
                LLVMGenerator.zext_bool_to_double("%" + (LLVMGenerator.reg - 1));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.DOUBLE));
            }
        } else {
            error(ctx.getStart().getLine(), "Cannot cast this value");
        }
    }

    @Override
    public void exitPrintStatement(TODOLangParser.PrintStatementContext ctx) {
        String variableName = ctx.ID().getText();

        if (variableExists(variableName)) {
            VarType variableType = variables.get(variableName).type;

            switch (variableType) {
                case INT:
                    LLVMGenerator.printf_i32(getVarRegister(variableName));
                    break;
                case DOUBLE:
                    LLVMGenerator.printf_double(getVarRegister(variableName));
                    break;
                case BOOL:
                    LLVMGenerator.printf_bool(getVarRegister(variableName));
                    break;
                default:
                    error(ctx.getStart().getLine(), "Cannot print this type of variable");
            }
        } else {
            error(ctx.getStart().getLine(), "Variable " + variableName + " is not declared");
        }
    }


    @Override
    public void exitReadStatement(TODOLangParser.ReadStatementContext ctx) {
        String variableName = ctx.ID().getText();

        if (variableExists(variableName)) {
            VarType variableType = variables.get(variableName).type;

            switch (variableType) {
                case INT:
                    LLVMGenerator.scanf_i32(getVarRegister(variableName));
                    break;
                case DOUBLE:
                    LLVMGenerator.scanf_double(getVarRegister(variableName));
                    break;
                default:
                    error(ctx.getStart().getLine(), "Cannot read into this type of variable");
            }
        } else {
            error(ctx.getStart().getLine(), "Variable " + variableName + " is not declared");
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

    private void performAdd(Value v1, Value v2, TODOLangParser.TermContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                if (isVariable(v1) && isVariable(v2)) {
                    // Load variable
                    loadValue(v1, "i32");
                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    loadValue(v2, "i32");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.add_i32(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    loadValue(v1, "i32");

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.add_i32(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    loadValue(v1, "i32");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.add_i32(v1.name, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));


                } else {
                    LLVMGenerator.add_i32(v1.name, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                }
                break;
            case DOUBLE:
                if (isVariable(v1) && isVariable(v2)) {
                    // Load variable
                    loadValue(v1, "double");

                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    loadValue(v2, "double");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.add_double(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    loadValue(v1, "double");

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.add_double(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    loadValue(v2, "double");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.add_double(v1.name, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else {
                    LLVMGenerator.add_double(v1.name, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                }
                break;
            default:
                error(ctx.getStart().getLine(), "Can't add this type of values");
                break;
        }
    }

    private void performSub(Value v1, Value v2, TODOLangParser.TermContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                if (isVariable(v1) && isVariable(v2)) {
                    // Load variable
                    loadValue(v1, "i32");

                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    loadValue(v2, "i32");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.sub_i32(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    loadValue(v1, "i32");

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.sub_i32(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    loadValue(v2, "i32");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.sub_i32(v1.name, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                } else {
                    LLVMGenerator.sub_i32(v1.name, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                }
                break;
            case DOUBLE:
                if (isVariable(v1) && isVariable(v2)) {

                    // Load variable
                    loadValue(v1, "double");

                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    loadValue(v2, "double");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.sub_double(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    loadValue(v1, "double");

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.sub_double(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    loadValue(v2, "double");

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.sub_double(v1.name, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else {
                    LLVMGenerator.sub_double(v1.name, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                }
                break;
            default:
                error(ctx.getStart().getLine(), "Can't subtract this type of values");
                break;
        }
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
            generateMultiplicationCode(v1, v2, "i32");
            break;
        case DOUBLE:
            generateMultiplicationCode(v1, v2, "double");
            break;
        default:
            error(ctx.getStart().getLine(), "Invalid types for multiplication");
            break;
    }
}

    private void performDivision(Value v1, Value v2, TODOLangParser.FactorContext ctx) {
    switch (checkTypes(v1, v2)) {
        case INT:
            generateDivisionCode(v1, v2, "i32");
            break;
        case DOUBLE:
            generateDivisionCode(v1, v2, "double");
            break;
        default:
            error(ctx.getStart().getLine(), "Invalid types for division");
            break;
    }
}

    private void generateMultiplicationCode(Value v1, Value v2, String type) {
    String reg1 = loadValue(v1, type);
    String reg2 = loadValue(v2, type);
    if (type.equals("i32")) {
        LLVMGenerator.mult_i32(reg1, reg2);
    } else {
        LLVMGenerator.mult_double(reg1, reg2);
    }
    stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
}

    private void generateDivisionCode(Value v1, Value v2, String type) {
    String reg1 = loadValue(v1, type);
    String reg2 = loadValue(v2, type);
    if (type.equals("i32")) {
        LLVMGenerator.div_i32(reg1, reg2);
    } else {
        LLVMGenerator.div_double(reg1, reg2);
    }
    stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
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
            default:
                error(ctx.getStart().getLine(), "Invalid types for comparison");
                break;
        }
    }

    private void generateComparisonCode(Value v1, Value v2, Value operator, String type) {
        String reg1 = loadValue(v1, type);
        String reg2 = loadValue(v2, type);
        if (type.equals("i32")) {
            LLVMGenerator.cmp_i32(operator.name, reg1, reg2);
        } else {
            LLVMGenerator.cmp_double(operator.name, reg1, reg2);
        }
        stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.BOOL));
    }

    @Override
    public void enterEquality(TODOLangParser.EqualityContext ctx) {
        if(ctx.getChildCount() > 1){
            if (ctx.EQUAL() != null) {
                stack.push(new Value("==", VarType.SYMBOL));
            } else if(ctx.NOT_EQUAL() != null){
                stack.push(new Value("!=", VarType.SYMBOL));
            } else {
                error(ctx.getStart().getLine(), "Invalid equality operator");
            }
        }
    }

    @Override
    public void exitEquality(TODOLangParser.EqualityContext ctx) {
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
                performEquality(v1, v2, operator, ctx);
            } else {
                error(ctx.getStart().getLine(), "Expected an operator");
            }

        }
    }

    private void performEquality(Value v1, Value v2, Value operator, TODOLangParser.EqualityContext ctx) {
        switch (checkTypes(v1, v2)) {
            case INT:
                generateEqualityCode(v1, v2, operator, "i32");
                break;
            case DOUBLE:
                generateEqualityCode(v1, v2, operator, "double");
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid types for equality");
                break;
        }
    }

    private void generateEqualityCode(Value v1, Value v2, Value operator, String type) {
        String reg1 = loadValue(v1, type);
        String reg2 = loadValue(v2, type);
        if (type.equals("i32")) {
            LLVMGenerator.cmp_i32(operator.name, reg1, reg2);
        } else {
            LLVMGenerator.cmp_double(operator.name, reg1, reg2);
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
        LLVMGenerator.start_section("end");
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
                LLVMGenerator.cond_start_if(loadValue(compare, "bool"));
                break;
            case "if-else":
                LLVMGenerator.cond_start_if_else(loadValue(compare, "bool"));
                break;
            default:
                error(ctx.getStart().getLine(), "Invalid conditional");
        }
    }

    @Override
    public void enterIfBlock(TODOLangParser.IfBlockContext ctx) {
        // Start if section of if conditional
        LLVMGenerator.start_section("true");
    }

    @Override
    public void exitIfBlock(TODOLangParser.IfBlockContext ctx) {
        // End if section of if conditional
        LLVMGenerator.break_section("end");
    }

    @Override
    public void enterElseBlock(TODOLangParser.ElseBlockContext ctx) {
        // Start else section of if conditional
        LLVMGenerator.start_section("false");
    }

    @Override
    public void exitElseBlock(TODOLangParser.ElseBlockContext ctx) {
        // End else section of if conditional
        LLVMGenerator.break_section("end");
    }

    // FORS (might require changes)
    @Override
    public void enterLoop(TODOLangParser.LoopContext ctx) {
        //  Alloc counter
        LLVMGenerator.declare_i32();
        //  Initialize counter to 0
        LLVMGenerator.assign_i32(String.valueOf(LLVMGenerator.reg-1), "0");
        //  Push counter to stack
        stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
        //  Add breaker to loop condition
        LLVMGenerator.break_section_loop("loop_condition");
    }

    @Override
    public void enterLoopCondition(TODOLangParser.LoopConditionContext ctx) {
        //  Start section
        LLVMGenerator.start_section("loop_condition");
    }

    @Override
    public void exitLoopCondition(TODOLangParser.LoopConditionContext ctx) {
        // Pop value
        Value value = stack.pop();
        // Pop counter
        Value counter = stack.pop();
        String counterId = counter.name.substring(1);
        // Check type
        if (value.type == VarType.INT) {
            // Load counter
            LLVMGenerator.load_i32(counterId);
            //  Compare counter to value
            LLVMGenerator.cmp_i32("<", "%"+(LLVMGenerator.reg-1), loadValue(value, "i32"));
            //  Prepare br llvm
            LLVMGenerator.cond_break_loop("%"+(LLVMGenerator.reg-1));
            //  Push counter back to stack
            stack.push(counter);
        } else {
            error(ctx.getStart().getLine(), "Invalid type for loop condition");
        }
    }

    @Override
    public void enterLoopBlock(TODOLangParser.LoopBlockContext ctx) {
        //  Start loop_body section
        LLVMGenerator.start_section("loop_body");
    }

    @Override
    public void exitLoopBlock(TODOLangParser.LoopBlockContext ctx) {
        //  Pop counter
        Value counter = stack.pop();
        //  Counters name i e.g. %1 but our load methods add % before so we need to change that
        //  Probably it should be changed in LLVMGenerator
        String counterId = counter.name.substring(1);
        //  Load counter
        LLVMGenerator.load_i32(counterId);
        //  add 1 to counter
        LLVMGenerator.add_i32("%"+(LLVMGenerator.reg-1), "1");
        // store new value in counter
        LLVMGenerator.assign_i32(counterId, "%"+(LLVMGenerator.reg-1));
        //  break section
        LLVMGenerator.break_section("loop_condition");
    }

    @Override
    public void exitLoop(TODOLangParser.LoopContext ctx) {
        LLVMGenerator.start_section("loop_exit");
    }


//  END OF CLASS
}
