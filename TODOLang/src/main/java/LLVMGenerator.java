import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

// class for breaker used in conditionals and loops
class Breaker{
   // label of the breaker (its practically number)
   String label;
   int counter;
   Breaker(String label, int counter){
      this.label = label;
      this.counter = counter;
   }
}

class LLVMGenerator{

   static String header_text = "";
   static String main_text = "";
   static int reg = 1;

   // used for breakers
   static int br = 0;
   static Stack<Breaker> breakers = new Stack<>();

   // Function declaration

   //Function call
   static void callFunction(VarType type, String id, List<Value> args){
      String writeType = "";
      switch (type){
         case INT -> writeType = "i32";
         case DOUBLE -> writeType = "double";
         case BOOL -> writeType = "i1";
         case VOID -> writeType = "void";
         case FLOAT32 -> writeType = "float";
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }
      // check if list of args is empty
      if(args.isEmpty()){
         // it means that the function is void
         main_text += "call "+writeType+" "+id+"()\n";
      }
      else{
         // it means that the function has args
         if (type == VarType.VOID){
            main_text += "call "+writeType+" "+id+"(";
         }else {
            main_text += "%"+reg+" = call "+writeType+" "+id+"(";
         }

         for(int i = 0; i < args.size(); i++){
            switch (args.get(i).type) {
               case INT -> writeType = "i32";
               case DOUBLE -> writeType = "double";
               case BOOL -> writeType = "i1";
               case FLOAT32 -> writeType = "float";
               default -> throw new IllegalArgumentException("Unknown type: " + args.get(i).type);
            }
            main_text += writeType+" "+args.get(i).name;
            if(i != args.size() - 1){
               main_text += ", ";
            }
         }
         main_text += ")\n";
      }
      reg++;
   }

   //  Start of function declaration
   static void defineFunc(String id, VarType type){
      String definedType = "";
      switch (type) {
         case INT -> definedType = "i32";
         case DOUBLE -> definedType = "double";
         case BOOL -> definedType = "i1";
         case VOID -> definedType = "void";
         case FLOAT32 -> definedType = "float";
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }
      main_text += "define "+definedType+" "+id;
   }

   static void addFuncParams(List<Value> args){
      String argType = "";
      main_text += "(";
      for(int i = 0; i < args.size(); i++){
         switch (args.get(i).type) {
            case INT -> argType = "i32";
            case DOUBLE -> argType = "double";
            case BOOL -> argType = "i1";
            case FLOAT32 -> argType = "float";
            default -> throw new IllegalArgumentException("Unknown type: " + args.get(i).type);
         }
         main_text += argType+" "+args.get(i).name;
         if(i != args.size() - 1){
            main_text += ", ";
         }
      }
      main_text += ") nounwind{\n";
   }

   static void ret(VarType type, String id){
      String retType = "";
      switch (type){
         case INT -> retType = "i32";
         case DOUBLE -> retType = "double";
         case BOOL -> retType = "i1";
         case VOID -> retType = "void";
         case FLOAT32 -> retType = "float";
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }
      main_text += "ret "+retType+" "+id+"\n";
   }

   static void endFunc(){
      main_text += "}\n";
   }

   static void retVoid(){
      main_text += "ret void\n";
   }

   static void condStartIf(String id){
       // lLvm code for if
       main_text += "br i1 "+id+", label %true"+br+", label %end"+br+"\n";
       //   push breaker to stack and set counter (3 for if)
       breakers.push(new Breaker(String.valueOf(br), 3));
       br++;
   }

   static void condStartIfElse(String id){
       // lLvm code for if-else
       main_text += "br i1 "+id+", label %true"+br+", label %false"+br+"\n";
       //   push breaker to stack and set counter (5 for if-else)
       breakers.push(new Breaker(String.valueOf(br), 5));
       br++;
   }

   static void startSection(String text){
      Breaker breaker = breakers.pop();
      main_text += text+breaker.label+":\n";
      breaker.counter--;
      if(breaker.counter > 0){breakers.push(breaker);}
      // If breaker was used we can use its number again
      //else{br--;}
   }

   static void breakSectionLoop(String text){
       main_text += "br label %"+text+br+"\n";
       //   init breaker for loops
       breakers.push(new Breaker(String.valueOf(br), 5));
       br++;
   }

   static void condBreakLoop(String cmpReg){
      Breaker breaker = breakers.pop();
      main_text += "br i1 "+cmpReg+", label %loop_body"+breaker.label+", label %loop_exit"+breaker.label+"\n";
      breaker.counter--;
      if(breaker.counter > 0){breakers.push(breaker);}
   }

   static void breakSection(String text){
      Breaker breaker = breakers.pop();
      main_text += "br label %"+text+breaker.label+"\n";
      breaker.counter--;
      breakers.push(breaker);
   }

   static void printfVal(String id, VarType type){
      String valType = "";
      String strp = "";
      switch(type){
         case INT:
            loadVariable(id, type);
            valType = "i32";
            strp = "@strpi";
            break;
         case DOUBLE:
            loadVariable(id, type);
            valType = "double";
            strp = "@strpd";
            break;
         case FLOAT32:
            loadVariable(id, type);
            valType = "float";
            strp = "@strpd";
            break;
         case BOOL:
            loadVariable(id, type);
            String register = "%"+(reg-1);
            zext_bool_to_int(register);
            valType = "i32";
            strp = "@strpi";
            break;
         default:
            break;
      }
      main_text += "%"+reg+" = call i32 (i8*, ...) @printf(i8* getelementptr inbounds ([4 x i8], ptr "+strp+", i32 0, i32 0), "+valType+" %"+(reg-1)+")\n";
      reg++;
   }

   static void declareVariable(VarType type){
      String llvmType;
      switch (type){
         case INT -> llvmType = "i32";
         case DOUBLE -> llvmType = "double";
         case BOOL -> llvmType = "i1";
         case FLOAT32 -> llvmType = "float";
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }
      main_text += "%"+reg+" = alloca "+llvmType+"\n";
      reg++;
   }

   static void declareGlobalVariable(String id, VarType type, String value){
      String llvmType;
      switch (type){
         case INT -> llvmType = "i32";
         case DOUBLE -> llvmType = "double";
         case BOOL -> llvmType = "i1";
         case FLOAT32 -> llvmType = "float";
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }
      main_text += id+" = global "+llvmType+" "+value+"\n";
   }

   static void declareGlobalArrayVariable(String id, VarType type, String size, ArrayList<String> values) {
      String llvmType;
      String alignment;

      switch (type) {
         case INT -> {
            llvmType = "i32";
         }
         case DOUBLE -> {
            llvmType = "double";
         }
         case BOOL -> {
            llvmType = "i1";
         }
         case FLOAT32 -> { // Zakładam, że FLOAT32 mapuje się na 'float' w LLVM IR
            llvmType = "float";
         }
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }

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

   static void declareLocalArrayVariable(VarType type, String size){
      String llvmType;
      switch (type){
         case INT -> llvmType = "i32";
         case DOUBLE -> llvmType = "double";
         case BOOL -> llvmType = "i1";
         case FLOAT32 -> llvmType = "float";
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }
      main_text += "%"+reg+" = alloca ["+size+" x "+llvmType+"]\n";
      reg++;
   }

   static void getPointerToArrayElement(String id, String size, String index, VarType type){
      String valType = "";
      switch(type){
         case INT -> valType = "i32";
         case DOUBLE -> valType = "double";
         case BOOL -> valType = "i1";
         case FLOAT32 -> valType = "float";
      }
      main_text += "%"+reg+" = getelementptr ["+size+" x "+valType+"], ptr "+id+", i32 0, i32 "+index+"\n";
      reg++;
   }

   static void assignVal(String id, String value, VarType type){
      String valType = "";
      switch(type){
         case INT -> valType = "i32";
         case DOUBLE -> valType = "double";
         case BOOL -> valType = "i1";
         case FLOAT32 -> valType = "float";
      }
      main_text += "store "+valType+" " + value + ", ptr " + id + "\n";
   }

   static void loadVariable(String id, VarType type){
      String valType = "";
      switch(type){
         case INT -> valType = "i32";
         case DOUBLE -> valType = "double";
         case BOOL -> valType = "i1";
         case FLOAT32 -> valType = "float";
      }
      main_text += "%"+reg+" = load "+valType+", ptr "+id+"\n";
      reg++;
   }

   static void addVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "add";
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fadd";
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fadd"; // lub fsub, fmul, fdiv odpowiednio
         }
      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   static void subVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "sub";
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fsub";
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fadd"; // lub fsub, fmul, fdiv odpowiednio
         }

      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   static void multVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "mul";
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fmul";
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fadd"; // lub fsub, fmul, fdiv odpowiednio
         }
      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   static void divVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "sdiv";
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fdiv";
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fadd"; // lub fsub, fmul, fdiv odpowiednio
         }
      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   static void sitofp(String id){
      main_text += "%"+reg+" = sitofp i32 "+id+" to double\n";
      reg++;
   }

   static void fptosi(String id){
      main_text += "%"+reg+" = fptosi double "+id+" to i32\n";
      reg++;
   }

   static void zext_bool_to_int(String id){
      main_text += "%"+reg+" = zext i1 "+id+" to i32\n";
      reg++;
   }

   static void zext_bool_to_double(String id){
      main_text += "%"+reg+" = zext i1 "+id+" to i32\n";
      String register = "%"+reg;
      reg++;
      sitofp(register);
   }


   //Dodanie funkcjonalności z naszej gramatyki, których wcześniej nie wyłapałem
   //badź jeszcze ich nie było

   // wczytanie wartości

   static void scanfVar(String id, VarType type){
      String size = "";
      String str = "";
      switch(type){
         case INT:
            size = "3";
            str = "@strs";
            break;
         case DOUBLE:
            size = "4";
            str = "@strsd";
            break;
         case FLOAT32:
            size = "4";
            str = "@strpf"; // dodaj globalną zmienną
            break;
      }
      main_text += "%"+reg+" = call i32 (i8*, ...) @__isoc99_scanf(i8* getelementptr inbounds (["+size+" x i8], ptr "+str+", i32 0, i32 0), ptr "+id+")\n";
      reg++;
   }

   // obsługa operatorów porównania dla całkowitych

   static void cmpI32(String op, String val1, String val2) {
      String llvmOp = switch (op) {
         case "==" -> "eq";
         case "!=" -> "ne";
         case "<"  -> "slt";
         case ">"  -> "sgt";
         case "<=" -> "sle";
         case ">=" -> "sge";
         default -> throw new IllegalArgumentException("Nieznany operator: " + op);
      };
      main_text += "%" + reg + " = icmp " + llvmOp + " i32 " + val1 + ", " + val2 + "\n";
      reg++;
   }

   // obsługa operatorów porównania dla rzeczywistych

   static void cmpDouble(String op, String val1, String val2) {
      String llvmOp = switch (op) {
         case "==" -> "oeq";
         case "!=" -> "one";
         case "<"  -> "olt";
         case ">"  -> "ogt";
         case "<=" -> "ole";
         case ">=" -> "oge";
         default -> throw new IllegalArgumentException("Nieznany operator: " + op);
      };
      main_text += "%" + reg + " = fcmp " + llvmOp + " double " + val1 + ", " + val2 + "\n";
      reg++;
   }

   static void cmpFloat(String op, String val1, String val2) {
      String llvmOp = switch (op) {
         case "==" -> "oeq";
         case "!=" -> "one";
         case "<"  -> "olt";
         case ">"  -> "ogt";
         case "<=" -> "ole";
         case ">=" -> "oge";
         default -> throw new IllegalArgumentException("Nieznany operator: " + op);
      };
      main_text += "%" + reg + " = fcmp " + llvmOp + " " + " float32 " + " " + val1 + ", " + val2 + "\n";
      reg++;
   }


   static void not_bool(String val) {
      main_text += "%" + reg + " = xor i1 " + val + ", 1\n";
      reg++;
   }

   // obsługa wyrażeń logicznych

   static void booleanOperations(String op, String val1, String val2) {
      String llvmOp = switch (op) {
         case "&&" -> "and";
         case "||" -> "or";
         case "^" -> "xor";
         default -> throw new IllegalArgumentException("Nieznany operator: " + op);
      };
      main_text += "%" + reg + " = " + llvmOp + " i1 " + val1 + ", " + val2 + "\n";
      reg++;
   }

   // liczby ujemne
   // ujemne całkowite

   static void negVal(String val, VarType type){
      String valType = "";
      switch(type){
         case INT -> valType = "sub i32 0, ";
         case DOUBLE -> valType = "fsub double 0.0, ";
      }
      main_text += "%" + reg + " = " + valType + val + "\n";
      reg++;
   }

   // reset (used for tests)
   static void reset() {
      header_text = "";
      main_text = "";
      reg = 1;
   }

   static String generate(){
      String text = "";
      text += "declare i32 @printf(i8*, ...)\n";
      text += "declare i32 @__isoc99_scanf(i8*, ...)\n";
      text += "@strpi = constant [4 x i8] c\"%d\\0A\\00\"\n";
      text += "@strpd = constant [4 x i8] c\"%f\\0A\\00\"\n";
      text += "@strs = constant [3 x i8] c\"%d\\00\"\n";
      text += "@strsd = constant [4 x i8] c\"%lf\\00\"\n";
      text += "@strpf = constant [4 x i8] c\"%f\\0A\\00\"\n";
      text += header_text;
      text += main_text;

      
      return text;
   }
}
