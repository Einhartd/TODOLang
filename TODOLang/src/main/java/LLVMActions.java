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
    public String name;
    public VarType type;
    public Value(String name, VarType type){
        this.name = name;
        this.type = type;
    }
}

public class LLVMActions extends TODOLangBaseListener{

    HashMap<String, VarType> variables = new HashMap<String, VarType>();
    Stack<Value> stack = new Stack<Value>();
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
                Value idVal = new Value(ctx.ID().getText(), VarType.VARIABLE);
                stack.push(idVal);
            } else {
                error(ctx.getStart().getLine(), "incorrect primary");
            }
        } else {}   // If more than 1 child it means there is another expression inside primary.
    }

}
