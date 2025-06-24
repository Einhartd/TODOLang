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
   static int header_reg = 1;
   static String currentFunctionName = "";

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
      currentFunctionName = id;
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
      String argType;
      main_text += "(";
      for(int i = 0; i < args.size(); i++){
         switch (args.get(i).type) {
            case INT:
               argType = "i32";
               break;
            case DOUBLE:
               argType = "double";
               break;
            case BOOL:
               argType = "i1";
               break;
            case FLOAT32:
               argType = "float";
               break;
            case STRING:
               // jeśli traktujesz stringi jako wskaźnik na buffer
               argType = "ptr";
               break;
            case VARIABLE:
               // obiekt klasy/struktury — przekazujemy jako wskaźnik
               argType = "ptr";
               break;
            default:
               throw new IllegalArgumentException("Unknown type: " + args.get(i).type);
         }
         main_text += argType + " " + args.get(i).name;
         if(i != args.size() - 1){
            main_text += ", ";
         }
      }
      main_text += ") nounwind{\n";
   }


   static void ret(VarType type, String id){
      if ("@main".equals(currentFunctionName)) {
         main_text += "ret i32 0\n";  // zamiast ret sum
         return;
      }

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
      String loadedValueRegister = "";

      switch(type){
         case INT:
            loadVariable(id, type);
            valType = "i32";
            strp = "@strpi";
            loadedValueRegister = "%"+(reg-1);
            break;
         case DOUBLE:
            loadVariable(id, type);
            valType = "double";
            strp = "@strpd";
            loadedValueRegister = "%"+(reg-1);
            break;
         case FLOAT32:
            loadVariable(id, type);
            valType = "double";
            strp = "@strpf";
            main_text += "%"+reg+" = fpext float %"+(reg-1)+" to double\n";
            loadedValueRegister = "%"+reg;
            reg++;
            break;
         case BOOL:
            loadVariable(id, type);
            String boolRegister = "%"+(reg-1);
            zext_bool_to_int(boolRegister);
            valType = "i32";
            strp = "@strpi";
            loadedValueRegister = "%"+(reg-1);
            break;
         case STRING:
            valType = "ptr";
            strp = "@.strps";
            loadedValueRegister = id;
            break;
         default:
            System.err.println("Unsupported type for printing: " + type);
            return;
      }

      String formatArraySize = "";
      switch(strp){
         case "@strpi": formatArraySize = "4"; break;
         case "@strpd": formatArraySize = "4"; break;
         case "@strpf": formatArraySize = "4"; break;
         case "@.strps": formatArraySize = "4"; break;
         case "@strs": formatArraySize = "3"; break;
         case "@strsd": formatArraySize = "4"; break;
         default: formatArraySize = "4";
      }

      main_text += "%"+reg+" = call i32 (ptr, ...) @printf(ptr getelementptr inbounds (["+formatArraySize+" x i8], ptr "+strp+", i32 0, i32 0), "+valType+" "+loadedValueRegister+")\n";
      reg++;
   }

   static void printSpace(){
      main_text += "%"+reg+" = call i32 (i8*, ...) @printf(i8* getelementptr inbounds ([2 x i8], ptr @str_space, i32 0, i32 0))\n";
      reg++;
   }

   static void declareVariable(VarType type){
      String llvmType;
      switch (type){
         case INT -> llvmType = "i32";
         case DOUBLE -> llvmType = "double";
         case BOOL -> llvmType = "i1";
         case FLOAT32 -> llvmType = "float";
         case VARIABLE-> llvmType = "ptr";    // alokacja wskaźnika dla obiektów/this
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

   static void declareStringLiteral(String value, int length){
      length = length + 1;
      String lengthStr = String.valueOf(length);
      header_text += "@.str."+header_reg+" = private unnamed_addr constant ["+lengthStr+" x i8] c\""+value+"\\00\"\n";
      header_reg++;
   }

   static void declareString(){
      main_text += "%"+reg+" = alloca [256 x i8]\n";
      reg++;
   }

   static void initializeStringBuffer(String id, String literal, int length){
      length++;
      // Get start of literal
      main_text += "%"+reg+" = getelementptr inbounds ["+length+" x i8], ptr "+literal+", i64 0, i64 0\n";
      int startLiteral = reg;
      reg++;
      // Copy string to buffer
      main_text += "call void @llvm.memcpy.p0.p0.i64(ptr "+id+", ptr %"+startLiteral+", i64 "+length+", i1 false)\n";
      // Get remaining buffer ptr
      main_text += "%"+reg+" = getelementptr inbounds i8, ptr "+id+", i64 "+length+"\n";
      int endBuffer = reg;
      reg++;
      // Calc sub of buffer
      main_text += "%"+reg+" = sub i64 256, "+length+"\n";
      int sub = reg;
      reg++;
      // Fill rest of buffer with 0
      main_text += "call void @llvm.memset.p0.i64(ptr %"+endBuffer+", i8 0, i64 %"+sub+", i1 false)\n";
   }

   static void copyStringBuffer(String fromString, String toString){
      main_text += "call void @llvm.memcpy.p0.p0.i64(ptr "+toString+", ptr "+fromString+", i64 256, i1 false)\n";
   }

   static void concatStrings(String output, String id1, String id2, int length1, int length2){
      // TODO
      int length = length1 + length2;
      // alloc tmp buffer
      main_text += "%"+reg+" = alloca [256 x i8]\n";
      String tmpBuffer = "%"+reg;
      reg++;
      // copy id1 to tmp buffer
      main_text += "call void @llvm.memcpy.p0.p0.i64(ptr "+tmpBuffer+", ptr "+id1+", i64 "+length1+", i1 false)\n";
      // find place to paste buffer
      main_text += "%"+reg+" = getelementptr inbounds i8, ptr "+tmpBuffer+", i64 "+length1+"\n";
      reg++;
      // copy id2 to tmp buffer
      main_text += "call void @llvm.memcpy.p0.p0.i64(ptr %"+(reg-1)+", ptr "+id2+", i64 "+length2+", i1 false)\n";
      // add null terminator
      main_text += "%"+reg+" = getelementptr inbounds i8, ptr "+tmpBuffer+", i64 "+length+"\n";
      reg++;
      main_text += "call void @llvm.memset.p0.i64(ptr %"+(reg-1)+", i8 0, i64 1, i1 false)\n";
      // fill tmp buffer with 0
      main_text += "%"+reg+" = getelementptr inbounds i8, ptr "+tmpBuffer+", i64 "+(length+1)+"\n";
      reg++;
      int toZero = 256 - length;
      main_text += "call void @llvm.memset.p0.i64(ptr %"+(reg-1)+", i8 0, i64 "+toZero+", i1 false)\n";

      // copy tmp buffer to id1
      main_text += "call void @llvm.memcpy.p0.p0.i64(ptr "+id1+", ptr "+tmpBuffer+", i64 256, i1 false)\n";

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
         case STRING -> valType = "ptr";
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
            operation = "fadd";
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
            operation = "fsub";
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
            operation = "fmul";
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
            operation = "fdiv";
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

   static void fpext(String id){
      main_text += "%"+reg+" = fpext float "+id+" to double\n";
      reg++;
   }

   static void fptrunc(String id){
      main_text += "%"+reg+" = fptrunc double "+id+" to float\n";
      reg++;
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
            size = "3";
            str = "@strpf";  // Nowy format specifier dla float
            break;
         case BOOL:
            size = "3";
            str = "@strs";
            break;
         case STRING:
            size = "3";
            str = "@.str.format_s";
            break;
         default:
            System.err.println("Nieobsługiwany typ dla scanf: " + type);
            return;
      }

      main_text += "%"+reg+" = call i32 (ptr, ...) @__isoc99_scanf(ptr getelementptr inbounds (["+size+" x i8], ptr "+str+", i32 0, i32 0), ptr "+id+")\n";
      reg++;
   }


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
      main_text += "%" + reg + " = fcmp " + llvmOp + " float " + val1 + ", " + val2 + "\n";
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

   // Definicja struktury - zapis do header_text
   static void defineStruct(String structName, List<VarType> fieldTypes) {
      StringBuilder sb = new StringBuilder();
      sb.append("%struct.").append(structName).append(" = type { ");
      for (int i = 0; i < fieldTypes.size(); i++) {
         sb.append(toLLVMType(fieldTypes.get(i)));
         if (i < fieldTypes.size() - 1) {
            sb.append(", ");
         }
      }
      sb.append(" }\n");
      header_text += sb.toString();
   }

   // Konwersja VarType na LLVM typ
   private static String toLLVMType(VarType type) {
      return switch (type) {
         case INT -> "i32";
         case DOUBLE -> "double";
         case FLOAT32 -> "float";
         case BOOL -> "i1";
         case VOID -> throw new IllegalArgumentException("Void type nie powinien być w strukturze");
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      };
   }

   // Alokacja zmiennej typu struktura w main_text
   static void declareStructVariable(String structName) {
      main_text += "%" + reg + " = alloca %struct." + structName + "\n";
      reg++;
   }

   // Pobranie wskaźnika do pola struktury (getelementptr)
   static void getPointerToStructField(String regName, String structName, int fieldIndex) {
      main_text += "%" + reg + " = getelementptr %struct." + structName + ", %struct." + structName + "* " + regName + ", i32 0, i32 " + fieldIndex + "\n";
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
      text += "@.strps = private unnamed_addr constant [4 x i8] c\"%s\\0A\\00\"\n";
      text += "@str_space = constant [2 x i8] c\" \\00\"\n";
      text += "declare void @llvm.memcpy.p0.p0.i64(ptr noalias nocapture writeonly, ptr noalias nocapture readonly, i64, i1 immarg)\n";
      text += "declare void @llvm.memset.p0.i64(ptr nocapture writeonly, i8, i64, i1 immarg)\n";
      text += "@.str.format_s = private unnamed_addr constant [3 x i8] c\"%s\\00\"\n";
      text += header_text;
      text += main_text;


      return text;
   }



}
