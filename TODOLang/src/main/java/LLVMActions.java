import java.util.HashMap;
import java.util.HashSet;
import java.util.Stack;

// enum for storing types of variables and variables itself
enum VarType{
    INT,
    DOUBLE,
    BOOL,
    UNKNOWN,
    VARIABLE}

// class enum used for storing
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

    void error(int line, String msg){
        System.err.println("Error, line"+line+", "+msg);
        System.exit(1);
    }

    //Pushes detected type of variable to the typeStack for later use.
    //TODO check if it works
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
    //TODO check if it works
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
    //  TODO check if it works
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
        //  TODO
    }

    //  Handles negative numbers
    @Override
    public void exitUnary(TODOLangParser.UnaryContext ctx){
        //  check if unary has MINUS token attached (INT, DOUBLE, VARIABLE)
        if(ctx.MINUS() != null){
            // get value from stack
            Value v = stack.pop();
            // check type of value
            if(v.type == VarType.INT || v.type == VarType.DOUBLE){
                //  Add '-' before number
                v.name = "-" + v.name;
                // Push back to stack
                stack.push(v);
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
                }
            }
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
        // TODO ADD CASTS
    }

//  END OF CLASS
}

