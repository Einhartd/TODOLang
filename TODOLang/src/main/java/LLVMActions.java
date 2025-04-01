import java.util.HashMap;
import java.util.HashSet;
import java.util.Stack;

enum VarType{
    INT,
    DOUBLE,
    BOOL,
    UNKNOWN}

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

}
