import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

/**
 * Breaker class used for managing labels in conditionals and loops
 * Helps track nested control structures and their corresponding LLVM labels
 */
class Breaker{
   String label;    // Label identifier (practically a number)
   int counter;     // Counter for nested structures

   Breaker(String label, int counter){
      this.label = label;
      this.counter = counter;
   }
}

/**
 * LLVM IR Generator for TODOLang
 * This class generates LLVM Intermediate Representation code from TODOLang constructs
 * Handles variables, functions, control flow, arithmetic operations, and more
 */
class LLVMGenerator{

   // =============================================================================
   // CLASS FIELDS
   // =============================================================================

   static String header_text = "";        // LLVM header declarations (structs, globals)
   static String main_text = "";          // Main LLVM code body
   static int reg = 1;                    // Current register counter for main code
   static int header_reg = 1;             // Register counter for header declarations
   static String currentFunctionName = "";// Currently processed function name

   // Control flow management
   static int br = 0;                     // Branch counter for unique labels
   static Stack<Breaker> breakers = new Stack<>(); // Stack for nested control structures

   // =============================================================================
   // TYPE CONVERSION UTILITIES
   // =============================================================================

   /**
    * Converts VarType enum to corresponding LLVM type string for function contexts
    * Supports VOID type which is needed for function declarations
    * @param type The variable type from VarType enum
    * @return Corresponding LLVM type string
    * @throws IllegalArgumentException if type is not supported
    */
   private static String toLLVMTypeForFunction(VarType type) {
      return switch (type) {
         case INT -> "i32";
         case DOUBLE -> "double";
         case FLOAT32 -> "float";
         case BOOL -> "i1";
         case VOID -> "void";
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      };
   }

   /**
    * Converts VarType enum to corresponding LLVM type string for general use
    * Does NOT support VOID type (throws exception for structures)
    * @param type The variable type from VarType enum
    * @return Corresponding LLVM type string
    * @throws IllegalArgumentException if type is VOID or unknown
    */
   private static String toLLVMType(VarType type) {
      return switch (type) {
         case INT -> "i32";
         case DOUBLE -> "double";
         case FLOAT32 -> "float";
         case BOOL -> "i1";
         case VOID -> throw new IllegalArgumentException("Void type should not be used in structures");
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      };
   }

   /**
    * Converts comparison operator string to LLVM fcmp operator
    * Used for floating-point comparisons
    * @param op Comparison operator (==, !=, <, >, <=, >=)
    * @return Corresponding LLVM fcmp operator
    * @throws IllegalArgumentException if operator is unknown
    */
   private static String toFcmpOperator(String op) {
      return switch (op) {
         case "==" -> "oeq";   // Ordered equal
         case "!=" -> "one";   // Ordered not equal
         case "<"  -> "olt";   // Ordered less than
         case ">"  -> "ogt";   // Ordered greater than
         case "<=" -> "ole";   // Ordered less than or equal
         case ">=" -> "oge";   // Ordered greater than or equal
         default -> throw new IllegalArgumentException("Unknown operator: " + op);
      };
   }

   // =============================================================================
   // FUNCTION MANAGEMENT
   // =============================================================================

   /**
    * Generates LLVM function call instruction
    * Handles both void and non-void functions with optional arguments
    * @param type Return type of the function
    * @param id Function identifier/name
    * @param args List of function arguments
    */
   static void callFunction(VarType type, String id, List<Value> args){
      String writeType = toLLVMTypeForFunction(type);

      // Handle functions without arguments
      if(args.isEmpty()){
         main_text += "call "+writeType+" "+id+"()\n";
      }
      else{
         // Handle functions with arguments
         if (type == VarType.VOID){
            main_text += "call "+writeType+" "+id+"(";
         }else {
            main_text += "%"+reg+" = call "+writeType+" "+id+"(";
         }

         // Add function arguments
         for(int i = 0; i < args.size(); i++){
            main_text += toLLVMTypeForFunction(args.get(i).type)+" "+args.get(i).name;
            if(i != args.size() - 1){
               main_text += ", ";
            }
         }
         main_text += ")\n";
      }
      reg++;
   }

   /**
    * Starts function definition with return type and name
    * @param id Function identifier/name
    * @param type Return type of the function
    */
   static void defineFunc(String id, VarType type){
      currentFunctionName = id;
      main_text += "define "+toLLVMTypeForFunction(type)+" "+id;
   }

   /**
    * Generates return statement for functions
    * Special handling for main function (returns 0)
    * @param type Type of returned value
    * @param id Register or value to return
    */
   static void ret(VarType type, String id){
      if ("@main".equals(currentFunctionName)) {
         main_text += "ret i32 0\n";  // Main function always returns 0
         return;
      }
      main_text += "ret "+toLLVMTypeForFunction(type)+" "+id+"\n";
   }

   /**
    * Adds function parameters to function definition
    * Handles various parameter types including pointers for objects and strings
    * @param args List of function parameters
    */
   static void addFuncParams(List<Value> args){
      String argType;
      main_text += "(";
      for(int i = 0; i < args.size(); i++){
         argType = switch (args.get(i).type) {
            case INT -> "i32";
            case DOUBLE -> "double";
            case BOOL -> "i1";
            case FLOAT32 -> "float";
            case STRING -> "ptr";      // Strings passed as pointer to buffer
            case VARIABLE -> "ptr";    // Class/struct objects passed as pointer
            default -> throw new IllegalArgumentException("Unknown type: " + args.get(i).type);
         };
         main_text += argType + " " + args.get(i).name;
         if(i != args.size() - 1){
            main_text += ", ";
         }
      }
      main_text += ") nounwind{\n";
   }

   /**
    * Ends function definition
    */
   static void endFunc(){
      main_text += "}\n";
   }

   /**
    * Generates void return statement
    */
   static void retVoid(){
      main_text += "ret void\n";
   }

   // =============================================================================
   // CONTROL FLOW - CONDITIONALS
   // =============================================================================

   /**
    * Starts if statement (without else)
    * @param id Register containing boolean condition
    */
   static void condStartIf(String id){
      main_text += "br i1 "+id+", label %true"+br+", label %end"+br+"\n";
      breakers.push(new Breaker(String.valueOf(br), 3));  // Counter 3 for if
      br++;
   }

   /**
    * Starts if-else statement
    * @param id Register containing boolean condition
    */
   static void condStartIfElse(String id){
      main_text += "br i1 "+id+", label %true"+br+", label %false"+br+"\n";
      breakers.push(new Breaker(String.valueOf(br), 5));  // Counter 5 for if-else
      br++;
   }

   /**
    * Starts a labeled section (true, false, end blocks)
    * @param text Label prefix (true, false, end)
    */
   static void startSection(String text){
      Breaker breaker = breakers.pop();
      main_text += text+breaker.label+":\n";
      breaker.counter--;
      if(breaker.counter > 0){breakers.push(breaker);}
   }

   // =============================================================================
   // CONTROL FLOW - LOOPS
   // =============================================================================

   /**
    * Starts loop structure and initializes loop breaker
    */
   static void breakSectionLoop(){
      main_text += "br label %"+ "loop_condition" +br+"\n";
      breakers.push(new Breaker(String.valueOf(br), 5));  // Counter 5 for loops
      br++;
   }

   /**
    * Generates conditional branch for loop continuation
    * @param cmpReg Register containing loop condition result
    */
   static void condBreakLoop(String cmpReg){
      Breaker breaker = breakers.pop();
      main_text += "br i1 "+cmpReg+", label %loop_body"+breaker.label+", label %loop_exit"+breaker.label+"\n";
      breaker.counter--;
      if(breaker.counter > 0){breakers.push(breaker);}
   }

   /**
    * Generates unconditional branch to specified label
    * @param text Label prefix for branch target
    */
   static void breakSection(String text){
      Breaker breaker = breakers.pop();
      main_text += "br label %"+text+breaker.label+"\n";
      breaker.counter--;
      breakers.push(breaker);
   }

   // =============================================================================
   // I/O OPERATIONS
   // =============================================================================

   /**
    * Generates printf call for printing variables
    * Handles type-specific formatting and conversions
    * @param id Variable identifier or register
    * @param type Type of variable to print
    */
   static void printfVal(String id, VarType type){
      String valType;
      String strp;          // Format string pointer
      String loadedValueRegister;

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
            // Convert float to double for printf
            main_text += "%"+reg+" = fpext float %"+(reg-1)+" to double\n";
            loadedValueRegister = "%"+reg;
            reg++;
            break;
         case BOOL:
            loadVariable(id, type);
            String boolRegister = "%"+(reg-1);
            zext_bool_to_int(boolRegister);  // Convert bool to int for printing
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

      String formatArraySize = "4";
      main_text += "%"+reg+" = call i32 (ptr, ...) @printf(ptr getelementptr inbounds (["+formatArraySize+" x i8], ptr "+strp+", i32 0, i32 0), "+valType+" "+loadedValueRegister+")\n";
      reg++;
   }

   /**
    * Generates scanf call for reading input into variables
    * Handles type-specific format specifiers
    * @param id Variable identifier to read into
    * @param type Type of variable to read
    */
   static void scanfVar(String id, VarType type){
      String size;
      String str;          // Format string identifier

      switch(type){
         case INT, BOOL:
            size = "3";
            str = "@strs";
            break;
         case DOUBLE:
            size = "4";
            str = "@strsd";
            break;
         case FLOAT32:
            size = "3";
            str = "@strpf";
            break;
         case STRING:
            size = "3";
            str = "@.str.format_s";
            break;
         default:
            System.err.println("Unsupported type for scanf: " + type);
            return;
      }

      main_text += "%"+reg+" = call i32 (ptr, ...) @__isoc99_scanf(ptr getelementptr inbounds (["+size+" x i8], ptr "+str+", i32 0, i32 0), ptr "+id+")\n";
      reg++;
   }

   // =============================================================================
   // VARIABLE MANAGEMENT
   // =============================================================================

   /**
    * Declares a local variable by allocating stack space
    * @param type Type of variable to declare
    */
   static void declareVariable(VarType type){
      String llvmType;
      switch (type){
         case INT -> llvmType = "i32";
         case DOUBLE -> llvmType = "double";
         case BOOL -> llvmType = "i1";
         case FLOAT32 -> llvmType = "float";
         case VARIABLE-> llvmType = "ptr";    // Pointer allocation for objects
         default -> throw new IllegalArgumentException("Unknown type: " + type);
      }
      main_text += "%"+reg+" = alloca "+llvmType+"\n";
      reg++;
   }

   /**
    * Declares a global variable with initial value
    * @param id Variable identifier
    * @param type Variable type
    * @param value Initial value
    */
   static void declareGlobalVariable(String id, VarType type, String value) {
      String llvmType = toLLVMType(type);
      main_text += id + " = global " + llvmType + " " + value + "\n";
   }

   /**
    * Declares a local array variable
    * @param type Element type of the array
    * @param size Array size
    */
   static void declareLocalArrayVariable(VarType type, String size) {
      String llvmType = toLLVMType(type);
      main_text += "%" + reg + " = alloca [" + size + " x " + llvmType + "]\n";
      reg++;
   }

   /**
    * Declares a global array variable with optional initialization
    * @param id Array identifier
    * @param type Element type of the array
    * @param size Array size
    * @param values Initial values (can be empty)
    */
   static void declareGlobalArrayVariable(String id, VarType type, String size, ArrayList<String> values) {
      String llvmType = toLLVMType(type);

      // Create typed value list
      ArrayList<String> typedValues = new ArrayList<>();
      for (String value : values) {
         typedValues.add(llvmType + " " + value);
      }

      // Choose initializer
      String initializer;
      if (values.isEmpty()) {
         initializer = "zeroinitializer";
      } else {
         initializer = "[" + String.join(", ", typedValues) + "]";
      }

      main_text += id + " = global [" + size + " x " + llvmType + "] " + initializer + "\n";
   }

   /**
    * Assigns value to a variable
    * @param id Variable identifier
    * @param value Value to assign
    * @param type Type of the variable
    */
   static void assignVal(String id, String value, VarType type){
      String valType = toLLVMType(type);
      main_text += "store "+valType+" " + value + ", ptr " + id + "\n";
   }

   /**
    * Loads variable value into a register
    * @param id Variable identifier
    * @param type Type of the variable
    */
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

   // =============================================================================
   // ARRAY OPERATIONS
   // =============================================================================

   /**
    * Gets pointer to array element for access
    * @param id Array identifier
    * @param size Array size
    * @param index Element index
    * @param type Element type
    */
   static void getPointerToArrayElement(String id, String size, String index, VarType type){
      String valType = toLLVMType(type);
      main_text += "%"+reg+" = getelementptr ["+size+" x "+valType+"], ptr "+id+", i32 0, i32 "+index+"\n";
      reg++;
   }

   // =============================================================================
   // STRING OPERATIONS
   // =============================================================================

   /**
    * Declares a string literal in the header
    * @param value String content
    * @param length String length
    */
   static void declareStringLiteral(String value, int length){
      length = length + 1;  // Add null terminator
      String lengthStr = String.valueOf(length);
      header_text += "@.str."+header_reg+" = private unnamed_addr constant ["+lengthStr+" x i8] c\""+value+"\\00\"\n";
      header_reg++;
   }

   /**
    * Declares a string buffer (256 bytes)
    */
   static void declareString(){
      main_text += "%"+reg+" = alloca [256 x i8]\n";
      reg++;
   }

   /**
    * Initializes string buffer with literal content
    * @param id Buffer identifier
    * @param literal Literal identifier
    * @param length Literal length
    */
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
      // Calculate remaining buffer size
      main_text += "%"+reg+" = sub i64 256, "+length+"\n";
      int sub = reg;
      reg++;
      // Fill rest of buffer with zeros
      main_text += "call void @llvm.memset.p0.i64(ptr %"+endBuffer+", i8 0, i64 %"+sub+", i1 false)\n";
   }

   /**
    * Copies content from one string buffer to another
    * @param fromString Source buffer
    * @param toString Destination buffer
    */
   static void copyStringBuffer(String fromString, String toString){
      main_text += "call void @llvm.memcpy.p0.p0.i64(ptr "+toString+", ptr "+fromString+", i64 256, i1 false)\n";
   }

   // =============================================================================
   // ARITHMETIC OPERATIONS
   // =============================================================================

   /**
    * Generates addition operation
    * @param val1 First operand
    * @param val2 Second operand
    * @param type Operand type
    */
   static void addVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "add";      // Integer addition
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fadd";     // Floating-point addition
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fadd";     // Floating-point addition
         }
      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   /**
    * Generates subtraction operation
    * @param val1 First operand
    * @param val2 Second operand
    * @param type Operand type
    */
   static void subVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "sub";      // Integer subtraction
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fsub";     // Floating-point subtraction
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fsub";     // Floating-point subtraction
         }
      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   /**
    * Generates multiplication operation
    * @param val1 First operand
    * @param val2 Second operand
    * @param type Operand type
    */
   static void multVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "mul";      // Integer multiplication
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fmul";     // Floating-point multiplication
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fmul";     // Floating-point multiplication
         }
      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   /**
    * Generates division operation
    * @param val1 First operand
    * @param val2 Second operand
    * @param type Operand type
    */
   static void divVal(String val1, String val2, VarType type){
      String valType = "";
      String operation = "";
      switch(type){
         case INT -> {
            valType = "i32";
            operation = "sdiv";     // Signed integer division
         }
         case DOUBLE -> {
            valType = "double";
            operation = "fdiv";     // Floating-point division
         }
         case FLOAT32 -> {
            valType = "float";
            operation = "fdiv";     // Floating-point division
         }
      }
      main_text += "%"+reg+" = "+operation+" "+valType+" "+val1+", "+val2+"\n";
      reg++;
   }

   /**
    * Generates negation operation
    * @param val Value to negate
    * @param type Value type
    */
   static void negVal(String val, VarType type){
      String valType = "";
      switch(type){
         case INT -> valType = "sub i32 0, ";           // Integer negation
         case DOUBLE -> valType = "fsub double 0.0, ";  // Double negation
      }
      main_text += "%" + reg + " = " + valType + val + "\n";
      reg++;
   }

   // =============================================================================
   // TYPE CONVERSION OPERATIONS
   // =============================================================================

   /**
    * Converts signed integer to floating-point (double)
    * @param id Register containing integer value
    */
   static void sitofp(String id){
      main_text += "%"+reg+" = sitofp i32 "+id+" to double\n";
      reg++;
   }

   /**
    * Converts floating-point to signed integer
    * @param id Register containing floating-point value
    */
   static void fptosi(String id){
      main_text += "%"+reg+" = fptosi double "+id+" to i32\n";
      reg++;
   }

   /**
    * Zero-extends boolean to integer
    * @param id Register containing boolean value
    */
   static void zext_bool_to_int(String id){
      main_text += "%"+reg+" = zext i1 "+id+" to i32\n";
      reg++;
   }

   /**
    * Zero-extends boolean to double (via integer)
    * @param id Register containing boolean value
    */
   static void zext_bool_to_double(String id){
      main_text += "%"+reg+" = zext i1 "+id+" to i32\n";
      String register = "%"+reg;
      reg++;
      sitofp(register);
   }

   /**
    * Truncates double to float
    * @param id Register containing double value
    */
   static void fptrunc(String id){
      main_text += "%"+reg+" = fptrunc double "+id+" to float\n";
      reg++;
   }

   // =============================================================================
   // COMPARISON OPERATIONS
   // =============================================================================

   /**
    * Generates integer comparison
    * @param op Comparison operator
    * @param val1 First operand
    * @param val2 Second operand
    */
   static void cmpI32(String op, String val1, String val2) {
      String llvmOp = switch (op) {
         case "==" -> "eq";   // Equal
         case "!=" -> "ne";   // Not equal
         case "<"  -> "slt";  // Signed less than
         case ">"  -> "sgt";  // Signed greater than
         case "<=" -> "sle";  // Signed less than or equal
         case ">=" -> "sge";  // Signed greater than or equal
         default -> throw new IllegalArgumentException("Unknown operator: " + op);
      };
      main_text += "%" + reg + " = icmp " + llvmOp + " i32 " + val1 + ", " + val2 + "\n";
      reg++;
   }

   /**
    * Generates floating-point comparison (generic)
    * @param op Comparison operator
    * @param val1 First operand
    * @param val2 Second operand
    * @param llvmType LLVM floating-point type (float or double)
    */
   static void cmpFloat(String op, String val1, String val2, String llvmType) {
      String llvmOp = toFcmpOperator(op);
      main_text += "%" + reg + " = fcmp " + llvmOp + " " + llvmType + " " + val1 + ", " + val2 + "\n";
      reg++;
   }

   /**
    * Generates double precision floating-point comparison
    * @param op Comparison operator
    * @param val1 First operand
    * @param val2 Second operand
    */
   static void cmpDouble(String op, String val1, String val2) {
      cmpFloat(op, val1, val2, "double");
   }

   /**
    * Generates single precision floating-point comparison
    * @param op Comparison operator
    * @param val1 First operand
    * @param val2 Second operand
    */
   static void cmpFloat32(String op, String val1, String val2) {
      cmpFloat(op, val1, val2, "float");
   }

   // =============================================================================
   // BOOLEAN OPERATIONS
   // =============================================================================

   /**
    * Generates boolean NOT operation
    * @param val Register containing boolean value
    */
   static void not_bool(String val) {
      main_text += "%" + reg + " = xor i1 " + val + ", 1\n";
      reg++;
   }

   /**
    * Generates boolean binary operations (AND, OR, XOR)
    * @param op Boolean operator (&&, ||, ^)
    * @param val1 First boolean operand
    * @param val2 Second boolean operand
    */
   static void booleanOperations(String op, String val1, String val2) {
      String llvmOp = switch (op) {
         case "&&" -> "and";  // Logical AND
         case "||" -> "or";   // Logical OR
         case "^" -> "xor";   // Logical XOR
         default -> throw new IllegalArgumentException("Unknown operator: " + op);
      };
      main_text += "%" + reg + " = " + llvmOp + " i1 " + val1 + ", " + val2 + "\n";
      reg++;
   }

   // =============================================================================
   // STRUCTURE OPERATIONS
   // =============================================================================

   /**
    * Defines a structure type in the header
    * @param structName Name of the structure
    * @param fieldTypes List of field types
    */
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

   /**
    * Declares a structure variable (allocates memory)
    * @param structName Name of the structure type
    */
   static void declareStructVariable(String structName) {
      main_text += "%" + reg + " = alloca %struct." + structName + "\n";
      reg++;
   }

   /**
    * Gets pointer to structure field using getelementptr
    * @param regName Register containing structure pointer
    * @param structName Structure type name
    * @param fieldIndex Index of the field (0-based)
    */
   static void getPointerToStructField(String regName, String structName, int fieldIndex) {
      main_text += "%" + reg + " = getelementptr %struct." + structName + ", %struct." + structName + "* " + regName + ", i32 0, i32 " + fieldIndex + "\n";
      reg++;
   }

   // =============================================================================
   // UTILITY METHODS
   // =============================================================================

   /**
    * Resets generator state (used for testing)
    */
   static void reset() {
      header_text = "";
      main_text = "";
      reg = 1;
   }

   /**
    * Generates complete LLVM IR code with runtime declarations
    * Combines header declarations with main code and adds necessary runtime functions
    * @return Complete LLVM IR code as string
    */
   static String generate(){
      String text = "";

      // Runtime function declarations
      text += "declare i32 @printf(i8*, ...)\n";                    // Printf function for output
      text += "declare i32 @__isoc99_scanf(i8*, ...)\n";           // Scanf function for input

      // Format string constants for printf
      text += "@strpi = constant [4 x i8] c\"%d\\0A\\00\"\n";      // Integer format string
      text += "@strpd = constant [4 x i8] c\"%f\\0A\\00\"\n";      // Double format string
      text += "@strs = constant [3 x i8] c\"%d\\00\"\n";           // Integer input format
      text += "@strsd = constant [4 x i8] c\"%lf\\00\"\n";         // Double input format
      text += "@strpf = constant [4 x i8] c\"%f\\0A\\00\"\n";      // Float format string
      text += "@.strps = private unnamed_addr constant [4 x i8] c\"%s\\0A\\00\"\n"; // String format
      text += "@str_space = constant [2 x i8] c\" \\00\"\n";       // Space character

      // Memory manipulation function declarations
      text += "declare void @llvm.memcpy.p0.p0.i64(ptr noalias nocapture writeonly, ptr noalias nocapture readonly, i64, i1 immarg)\n";
      text += "declare void @llvm.memset.p0.i64(ptr nocapture writeonly, i8, i64, i1 immarg)\n";

      // Additional format strings
      text += "@.str.format_s = private unnamed_addr constant [3 x i8] c\"%s\\00\"\n";  // String input format

      // Add user-defined header content (structs, globals, etc.)
      text += header_text;

      // Add main program code
      text += main_text;

      return text;
   }
}