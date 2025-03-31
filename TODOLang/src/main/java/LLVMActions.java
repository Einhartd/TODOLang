import java.util.HashMap;
import java.util.HashSet;
import java.util.Stack;

enum VarType{
    INT,
    DOUBLE,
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

}
