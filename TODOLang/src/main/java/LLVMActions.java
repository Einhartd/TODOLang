import java.util.HashMap;
import java.util.HashSet;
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
    HashMap<String, VarType> variables = new HashMap<String, VarType>();
    //  Stack for values
    Stack<Value> stack = new Stack<Value>();
    //  Stack for types
    Stack<VarType> typeStack = new Stack<VarType>();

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

    //  Pushes detected value to the stack
    @Override
    public void exitPrimary(TODOLangParser.PrimaryContext ctx){
        if (ctx.getChildCount()==1){
            if(ctx.NUMBER() != null){   // Handling int
                Value number = new Value(ctx.NUMBER().getText(), VarType.INT);
                stack.push(number);
            } else if (ctx.REAL_NUMBER() != null){  // Handling double
                Value realNumber = new Value(ctx.REAL_NUMBER().getText(), VarType.DOUBLE);
                stack.push(realNumber);
            } else if (ctx.TRUE() != null){     // Handling true bool
                Value trueBoolean = new Value(ctx.TRUE().getText(), VarType.BOOL);
                stack.push(trueBoolean);
            } else if (ctx.FALSE() != null){    // Handling false bool
                Value falseBoolean = new Value(ctx.FALSE().getText(), VarType.BOOL);
                stack.push(falseBoolean);
            } else if (ctx.NULL() != null){     // Handling null
                Value nullVal = new Value(ctx.NULL().getText(), VarType.UNKNOWN);
                stack.push(nullVal);
            } else if (ctx.ID() != null){       // Handling variables
                //  Check if variable was declared before
                if(variables.containsKey(ctx.ID().getText())){
                    //  Detect variable and put on stack
                    Value idVal = new Value(ctx.ID().getText(), VarType.VARIABLE);
                    stack.push(idVal);
                }else{
                    error(ctx.getStart().getLine(), "incorrect primary: the variable from which the value is taken has not been declared");
                }
            } else {
                error(ctx.getStart().getLine(), "incorrect primary");
            }
        } else {}   // If more than 1 child it means there is another expression inside primary.
    }

    //  Handles assignment procedure
    @Override
    public void exitAssignment(TODOLangParser.AssignmentContext ctx){
        String ID = ctx.ID().getText();
        //Check if variable was declared before (check for key in hashmap)
        if(variables.containsKey(ID)){
            //  If true then get value from stack and check if it is the same type
            //  Check for type of value
            Value v = stack.pop();
            if(v.type == variables.get(ID) && v.type == VarType.INT){   //  Assign INT
                //  Generate llvm code (store value)
                LLVMGenerator.assign_i32(ID, v.name);
            }else if(v.type == variables.get(ID) && v.type == VarType.DOUBLE){  //  Assign DOUBLE
                LLVMGenerator.assign_double(ID, v.name);
            } else if (v.type == variables.get(ID) && v.type == VarType.BOOL) { //  Assign BOOL
                LLVMGenerator.assign_bool(ID, v.name);
            } else if (v.type == VarType.VARIABLE){ //  For variable from stack check if it only exists
                //  Detect variable type then load it. Remember the number of load register
                String varName = v.name;
                VarType varType = variables.get(varName);
                String register;
                if(varType == VarType.INT){
                    //  Load variable that would be assigned
                    LLVMGenerator.load_i32(varName);
                    // Get number of register where load occurred and pass to assign
                    register = "%"+ (LLVMGenerator.reg - 1);
                    LLVMGenerator.assign_i32(ID, register);
                } else if(varType == VarType.DOUBLE){
                    LLVMGenerator.load_double(varName);
                    register = "%"+ (LLVMGenerator.reg - 1);
                    LLVMGenerator.assign_double(ID, register);
                } else if(varType == VarType.BOOL){
                    LLVMGenerator.load_bool(varName);
                    register = "%"+ (LLVMGenerator.reg - 1);
                    LLVMGenerator.assign_bool(ID, register);
                } else {
                    error(ctx.getStart().getLine(), "incorrect assignment: the variable '" + varName + "' is invalid");
                }

                //  Then with assign, value = number of load register; ID = variable
            } else{
                error(ctx.getStart().getLine(), "incorrect assignment; value is not the same type as variable");
            }

        }else error(ctx.getStart().getLine(), "incorrect assignment; variable was not declared!");
    }

    //  Handles declaration procedure
    @Override
    public void exitDeclaration(TODOLangParser.DeclarationContext ctx){
        // pop type
        VarType variableType = typeStack.pop();
        // get ID
        String id = ctx.ID().getText();
        //  check if there is no variable assigned
        if(!variables.containsKey(id)){
            //  Assign in relation to type
            switch(variableType){
                case DOUBLE:
                    LLVMGenerator.declare_double(id);
                    variables.put(id, VarType.DOUBLE);
                    break;
                case INT:
                    LLVMGenerator.declare_i32(id);
                    variables.put(id, VarType.INT);
                    break;
                case BOOL:
                    LLVMGenerator.declare_bool(id);
                    variables.put(id, VarType.BOOL);
                    break;
                default:
                    break;
            }
            // check if declaration also has assignment (expression)
            if(ctx.expression()!=null){
                Value v = stack.pop();
                //  check if value from stack is variable
                switch (v.type){
                    case VARIABLE:
                        //  check for type of variable
                        if(variables.get(v.name)==VarType.INT){
                            //  load variable from stack
                            LLVMGenerator.load_i32(v.name);
                            // store loaded value into declared variable
                            LLVMGenerator.assign_i32(id, "%"+(LLVMGenerator.reg-1));
                        }else if(variables.get(v.name)==VarType.DOUBLE){
                            LLVMGenerator.load_double(v.name);
                            LLVMGenerator.assign_double(id, "%"+(LLVMGenerator.reg-1));
                        }else if(variables.get(v.name)==VarType.BOOL){
                            LLVMGenerator.load_bool(v.name);
                            LLVMGenerator.assign_bool(id, "%"+(LLVMGenerator.reg-1));
                        }
                        break;
                    case INT:
                        LLVMGenerator.assign_i32(id, v.name);
                        break;
                    case DOUBLE:
                        LLVMGenerator.assign_double(id, v.name);
                        break;
                    case BOOL:
                        LLVMGenerator.assign_bool(id, v.name);
                        break;
                }
            }
        } else {
            error(ctx.getStart().getLine(), "variable can't be declared!");
        }


    }

    //  Handles negative numbers
    @Override
    public void exitUnary(TODOLangParser.UnaryContext ctx){
        //  check if unary has MINUS token attached (INT, DOUBLE, VARIABLE)
        if(ctx.MINUS() != null){
            // get value from stack
            Value v = stack.pop();
            // check type of value
            if(v.type == VarType.INT || v.type == VarType.DOUBLE){  // Handles normal values and registers
                //  if that checks if value on stack is register
                if(v.name.startsWith("%") && v.type == VarType.INT){
                    // neg value in the register
                    LLVMGenerator.neg_i32(v.name);
                    // push on stack new register after negation
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                }else if (v.name.startsWith("%") && v.type == VarType.DOUBLE){
                    LLVMGenerator.neg_double(v.name);
                    stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.DOUBLE));
                }
                else { //  used for normal values
                    //  Add '-' before number
                    v.name = "-" + v.name;
                    // Push back to stack
                    stack.push(v);
                }
            } else if(v.type == VarType.VARIABLE){  // Unique procedure for VARIABLE
                // get variable from stack
                String varName = v.name;
                VarType varType = variables.get(varName);
                String register;
                if(varType == VarType.INT){
                    //  Load variable and save register
                    LLVMGenerator.load_i32(varName);
                    register = "%"+ (LLVMGenerator.reg - 1);
                    // neg variable
                    LLVMGenerator.neg_i32(register);
                    // assign neg value to variable
                    register = "%"+ (LLVMGenerator.reg - 1);
                    LLVMGenerator.assign_i32(varName, register);
                    // Push back to stack
                    stack.push(v);
                }else if(varType == VarType.DOUBLE){
                    // same procedure as before
                    LLVMGenerator.load_double(varName);
                    register = "%"+ (LLVMGenerator.reg - 1);
                    LLVMGenerator.neg_double(register);
                    register = "%"+ (LLVMGenerator.reg - 1);
                    LLVMGenerator.assign_double(varName, register);
                    stack.push(v);
                }
            }
        //  In else check if there is ! token before
        }else if(ctx.NOT() != null){
            // get variable from stack
            Value v = stack.pop();
            if(v.type == VarType.BOOL && v.name.equals("true")){
                // change true to false
                v.name = "false";
                stack.push(v);
            } else if(v.type == VarType.BOOL && v.name.equals("false")){
                v.name = "true";
                stack.push(v);
            } else if(v.type == VarType.VARIABLE){
                String varName = v.name;
                VarType varType = variables.get(varName);
                String register;
                if(varType == VarType.BOOL){
                    // load the variable
                    LLVMGenerator.load_bool(varName);
                    register = "%"+ (LLVMGenerator.reg - 1);
                    // negate the value
                    LLVMGenerator.not_bool(register);
                    // store negated value back
                    register = "%"+ (LLVMGenerator.reg - 1);
                    LLVMGenerator.assign_bool(varName, register);
                }
                //  TODO ADD ERROR
            }
        }
    }

    // Handles type casts of variables
    @Override
    public void exitTypeCast(TODOLangParser.TypeCastContext ctx){
        // Pop type from typestack
        VarType castType = typeStack.pop();
        // Pop value from stack
        Value v = stack.pop();
        // Check if v is variable
        if(v.type == VarType.VARIABLE){
            // check if variable has different type than cast and cast is to int
            if(variables.get(v.name) == VarType.DOUBLE && castType == VarType.INT){
                //  load variable to cast
                LLVMGenerator.load_double(v.name);
                //  cast
                LLVMGenerator.fptosi("%"+(LLVMGenerator.reg-1));
                //  push register to stack
                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
            } else if(variables.get(v.name) == VarType.INT && castType == VarType.DOUBLE){
                LLVMGenerator.load_i32(v.name);
                LLVMGenerator.sitofp("%"+(LLVMGenerator.reg-1));
                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.DOUBLE));
            }
        }else{
            error(ctx.getStart().getLine(), "Can't cast this value");
        }

    }

    @Override
    public void exitPrintStatement(TODOLangParser.PrintStatementContext ctx) {
        // Print works only for variables for now!!!
        // check if variable under ID exists (was declared)
        String id = ctx.ID().getText();
        if(variables.containsKey(id)){
            // check if variable is int
            if(variables.get(id) == VarType.INT){
                // print variable
                LLVMGenerator.printf_i32(id);
            }else if(variables.get(id) == VarType.DOUBLE){
                LLVMGenerator.printf_double(id);
            }
        }else {
            error(ctx.getStart().getLine(), "Variable " + id + " is not declared");
        }
    }

    @Override
    public void exitReadStatement(TODOLangParser.ReadStatementContext ctx) {
        // check if variable under ID exists (was declared)
        String id = ctx.ID().getText();
        if(variables.containsKey(id)){
            // check if variable is int
            if(variables.get(id) == VarType.INT){
                // scanf variable
                LLVMGenerator.scanf_i32(id);
            }else if(variables.get(id) == VarType.DOUBLE){
                LLVMGenerator.scanf_double(id);
            }
        }else {
            error(ctx.getStart().getLine(), "Variable " + id + " is not declared");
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
        // Check if there is more children in term
        if(children > 1){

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
                // ADD case
                if (v.type == VarType.SYMBOL && v.name.equals("+")) {
                    switch (checkTypes(v1, v2)){
                        // INTEGERS
                        case INT:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){
                                // Load variable
                                LLVMGenerator.load_i32(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_i32(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.add_i32(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if v1 is variable
                                LLVMGenerator.load_i32(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.add_i32(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if v2 is variable
                                LLVMGenerator.load_i32(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.add_i32(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.add_i32(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;

                        //  DOUBLE
                        case DOUBLE:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){
                                // Load variable
                                LLVMGenerator.load_double(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_double(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.add_double(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if ONLY v1 is variable
                                LLVMGenerator.load_double(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.add_double(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if ONLY v2 is variable
                                LLVMGenerator.load_double(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.add_double(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.add_double(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;

                        //  REST(ERROR)
                        default:
                            error(ctx.getStart().getLine(), "Can't add this value");
                            break;
                    }
                }

                // SUB case
                else if (v.type == VarType.SYMBOL && v.name.equals("-")) {
                    switch (checkTypes(v1, v2)){
                        // INTEGERS
                        case INT:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){
                                // Load variable
                                LLVMGenerator.load_i32(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_i32(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.sub_i32(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if v1 is variable
                                LLVMGenerator.load_i32(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.sub_i32(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if v2 is variable
                                LLVMGenerator.load_i32(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.sub_i32(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.sub_i32(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;
                        //  DOUBLE
                        case DOUBLE:
                            // Case for two variables
                            if(isVariable(v1) && isVariable(v2)){
                                // Load variable
                                LLVMGenerator.load_double(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_double(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.sub_double(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if ONLY v1 is variable
                                LLVMGenerator.load_double(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.sub_double(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if ONLY v2 is variable
                                LLVMGenerator.load_double(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.sub_double(v1.name, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            } else{ //  Case for other vals (normal and registers)
                                LLVMGenerator.sub_double(v1.name, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));
                            }
                            break;
                        //  REST(ERROR)
                        default:
                            error(ctx.getStart().getLine(), "Can't subtract this value");
                            break;
                    }

                }

                //  ERR case
                else {
                    error(ctx.getStart().getLine(), "Problem with add/sub!!!");
                }
            }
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
                                LLVMGenerator.load_i32(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_i32(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.mult_i32(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if v1 is variable
                                LLVMGenerator.load_i32(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.mult_i32(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if v2 is variable
                                LLVMGenerator.load_i32(v2.name);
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
                                LLVMGenerator.load_double(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_double(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.mult_double(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if ONLY v1 is variable
                                LLVMGenerator.load_double(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.mult_double(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if ONLY v2 is variable
                                LLVMGenerator.load_double(v2.name);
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
                                LLVMGenerator.load_i32(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_i32(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.div_i32(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if v1 is variable
                                LLVMGenerator.load_i32(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.div_i32(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if v2 is variable
                                LLVMGenerator.load_i32(v2.name);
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
                                LLVMGenerator.load_double(v1.name);
                                // Get register
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                // Same for second variable
                                LLVMGenerator.load_double(v2.name);
                                String reg2 = "%"+(LLVMGenerator.reg-1);
                                // Add values
                                LLVMGenerator.div_double(reg1, reg2);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(isVariable(v1) && !isVariable(v2)){    // Case if ONLY v1 is variable
                                LLVMGenerator.load_double(v1.name);
                                String reg1 = "%"+(LLVMGenerator.reg-1);
                                LLVMGenerator.div_double(reg1, v2.name);
                                stack.push(new Value("%"+(LLVMGenerator.reg-1), VarType.INT));

                            }else if(!isVariable(v1) && isVariable(v2)){    // Case if ONLY v2 is variable
                                LLVMGenerator.load_double(v2.name);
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
        VarType variableType = variables.get(value.name);
        return variableType != null ? variableType : VarType.UNKNOWN;
    }

    //  Helper method to check if a Value object represents a VARIABLE
    public boolean isVariable(Value value) {
        return value.type == VarType.VARIABLE;
    }


//  END OF CLASS
}

