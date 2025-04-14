import java.util.HashMap;
import java.util.HashSet;
import java.util.Stack;
import java.util.function.Consumer;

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


    //  Helper method to check variable register and type

    public String getVarRegister(String varName) {
        return variables.get(varName).name;
    }

    public VarType getVarType(String varName) {
        return variables.get(varName).type;
    }


    // CODE TO HANDLE TYPE CHECKING OF TWO VALUES
    // method used to check types of two values (used in arithmetic)
    // returns normal Vartype if two values are the same
    // returns Vartype UNKNOWN if they are different (no promotion)


    public VarType checkTypes(Value v1, Value v2) {
        // Resolve actual types, handling variable lookups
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
                value = new Value(ctx.TRUE().getText(), VarType.BOOL);
            } else if (ctx.FALSE() != null) {
                value = new Value(ctx.FALSE().getText(), VarType.BOOL);
            }
            // If primary is null
            else if (ctx.NULL() != null) {
                value = new Value(ctx.NULL().getText(), VarType.UNKNOWN);
            }
            // If primary is a variable
            else if (ctx.ID() != null) {
                String variableName = ctx.ID().getText();
                if (variables.containsKey(variableName)) {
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
        if(variables.containsKey(variableName)){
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
                        LLVMGenerator.load_i32(getVarRegister(variableName));
                        register = "%"+ (LLVMGenerator.reg - 1);
                        LLVMGenerator.assign_i32(getVarRegister(variableName), register);
                        break;
                    case DOUBLE:
                        LLVMGenerator.load_double(getVarRegister(variableName));
                        register = "%"+ (LLVMGenerator.reg - 1);
                        LLVMGenerator.assign_double(getVarRegister(variableName), register);
                        break;
                    case BOOL:
                        LLVMGenerator.load_bool(getVarRegister(variableName));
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
        if(!variables.containsKey(variableName)){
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
                            LLVMGenerator.load_i32(getVarRegister(value.name));
                            LLVMGenerator.assign_i32(getVarRegister(variableName), "%"+(LLVMGenerator.reg-1));
                            break;
                        case DOUBLE:
                            LLVMGenerator.load_double(getVarRegister(value.name));
                            LLVMGenerator.assign_double(getVarRegister(variableName), "%"+(LLVMGenerator.reg-1));
                            break;
                        case BOOL:
                            LLVMGenerator.load_bool(getVarRegister(value.name));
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
            LLVMGenerator.load_i32(getVarRegister(variableName));
            register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.neg_i32(register);
            register = "%" + (LLVMGenerator.reg - 1);
            LLVMGenerator.assign_i32(getVarRegister(variableName), register);
            stack.push(value);
        } else if (getVarType(variableName) == VarType.DOUBLE) {
            LLVMGenerator.load_double(getVarRegister(variableName));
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
            LLVMGenerator.load_bool(getVarRegister(variableName));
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
                LLVMGenerator.load_double(getVarRegister(value.name));
                LLVMGenerator.fptosi("%" + (LLVMGenerator.reg - 1));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.INT));
            } else if (sourceType == VarType.INT && targetType == VarType.DOUBLE) {
                // Load int variable and cast to double
                LLVMGenerator.load_i32(getVarRegister(value.name));
                LLVMGenerator.sitofp("%" + (LLVMGenerator.reg - 1));
                stack.push(new Value("%" + (LLVMGenerator.reg - 1), VarType.DOUBLE));
            }
        } else {
            error(ctx.getStart().getLine(), "Cannot cast this value");
        }
    }

    @Override
    public void exitPrintStatement(TODOLangParser.PrintStatementContext ctx) {
        String variableName = ctx.ID().getText();

        if (variables.containsKey(variableName)) {
            VarType variableType = variables.get(variableName).type;

            switch (variableType) {
                case INT:
                    LLVMGenerator.printf_i32(getVarRegister(variableName));
                    break;
                case DOUBLE:
                    LLVMGenerator.printf_double(getVarRegister(variableName));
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

        if (variables.containsKey(variableName)) {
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
                    LLVMGenerator.load_i32(getVarRegister(v1.name));
                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    LLVMGenerator.load_i32(getVarRegister(v2.name));

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.add_i32(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    LLVMGenerator.load_i32(getVarRegister(v1.name));

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.add_i32(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    LLVMGenerator.load_i32(getVarRegister(v2.name));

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
                    LLVMGenerator.load_double(getVarRegister(v1.name));

                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    LLVMGenerator.load_double(getVarRegister(v2.name));

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.add_double(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    LLVMGenerator.load_double(getVarRegister(v1.name));

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.add_double(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    LLVMGenerator.load_double(getVarRegister(v2.name));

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
                    LLVMGenerator.load_i32(getVarRegister(v1.name));

                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    LLVMGenerator.load_i32(getVarRegister(v2.name));

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.sub_i32(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    LLVMGenerator.load_i32(getVarRegister(v1.name));

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.sub_i32(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    LLVMGenerator.load_i32(getVarRegister(v2.name));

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
                    LLVMGenerator.load_double(getVarRegister(v1.name));

                    // Get register
                    String reg1 = "%"+(LLVMGenerator.reg-1);

                    // Same for second variable
                    LLVMGenerator.load_double(getVarRegister(v2.name));

                    String reg2 = "%"+(LLVMGenerator.reg-1);
                    // Add values
                    LLVMGenerator.sub_double(reg1, reg2);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (isVariable(v1) && !isVariable(v2)) {
                    LLVMGenerator.load_double(getVarRegister(v1.name));

                    String reg1 = "%"+(LLVMGenerator.reg-1);
                    LLVMGenerator.sub_double(reg1, v2.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                } else if (!isVariable(v1) && isVariable(v2)) {
                    LLVMGenerator.load_double(getVarRegister(v2.name));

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

        int children = ctx.getChildCount();
        // Check if there is more children in factor
        if(children > 1){
            // same start as term
            // Create tmp stack
            Stack<Value> tmpStack = new Stack<Value>();

            // push values from stack equal to num of children
            for(int i = 0; i < children; i++){
                tmpStack.push(stack.pop());
            }

            // Put first value from tmpStack to stack
            stack.push(tmpStack.pop());

            // While tmpStack is not empty
            while (!tmpStack.isEmpty()) {

                // Pop symbol from tmpStack
                Value v = tmpStack.pop();

                // Pop value from stack
                Value v1 = stack.pop();

                // Pop value from tmp stack
                Value v2 = tmpStack.pop();

                // Check if value is symbol and what symbol it is
                // MUL case
                if (v.type == VarType.SYMBOL && v.name.equals("*")) {
                    switch (checkTypes(v1, v2)){
                        // INTEGERS
                        case INT:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){

                                // Load variable
                                LLVMGenerator.load_i32(getVarRegister(v1.name));

                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable

                                LLVMGenerator.load_i32(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.mult_i32(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if v1 is variable

                                LLVMGenerator.load_i32(getVarRegister(v1.name));

                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.mult_i32(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if v2 is variable

                                LLVMGenerator.load_i32(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.mult_i32(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.mult_i32(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;

                        //  DOUBLE
                        case DOUBLE:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){
                                // Load variable
                                LLVMGenerator.load_double(getVarRegister(v1.name));
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);

                                // Same for second variable
                                LLVMGenerator.load_double(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.mult_double(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if ONLY v1 is variable

                                LLVMGenerator.load_double(getVarRegister(v1.name));

                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.mult_double(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if ONLY v2 is variable

                                LLVMGenerator.load_double(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.mult_double(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.mult_double(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;

                        //  REST(ERROR)
                        default:
                            error(ctx.getStart().getLine(), "Can't mult this values");
                            break;
                    }
                }

                // DIV case
                else if (v.type == VarType.SYMBOL && v.name.equals("/")) {
                    switch (checkTypes(v1, v2)){
                        // INTEGERS
                        case INT:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){

                                // Load variable
                                LLVMGenerator.load_i32(getVarRegister(v1.name));

                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);

                                // Same for second variable
                                LLVMGenerator.load_i32(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.div_i32(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if v1 is variable

                                LLVMGenerator.load_i32(getVarRegister(v1.name));

                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.div_i32(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if v2 is variable

                                LLVMGenerator.load_i32(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.div_i32(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.div_i32(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;
                        //  DOUBLE
                        case DOUBLE:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){

                                // Load variable
                                LLVMGenerator.load_double(getVarRegister(v1.name));

                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable

                                LLVMGenerator.load_double(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.div_double(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if ONLY v1 is variable

                                LLVMGenerator.load_double(getVarRegister(v1.name));

                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.div_double(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if ONLY v2 is variable

                                LLVMGenerator.load_double(getVarRegister(v2.name));

                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.div_double(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.div_double(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;
                        //  REST(ERROR)
                        default:
                            error(ctx.getStart().getLine(), "Can't div this values");
                            break;
                    }

                }

                //  ERR case
                else {
                    error(ctx.getStart().getLine(), "Problem with mult/div!!!");
                }
            }

        } else{}

    }




//  END OF CLASS
}
