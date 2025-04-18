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

   static void cond_start_if(String id){
       // lLvm code for if
       main_text += "br i1 "+id+", label %true"+br+", label %end"+br+"\n";
       //   push breaker to stack and set counter (3 for if)
       breakers.push(new Breaker(String.valueOf(br), 3));
       br++;
   }

   static void cond_start_if_else(String id){
       // lLvm code for if-else
       main_text += "br i1 "+id+", label %true"+br+", label %false"+br+"\n";
       //   push breaker to stack and set counter (5 for if-else)
       breakers.push(new Breaker(String.valueOf(br), 5));
       br++;
   }

   static void start_section(String text){
      Breaker breaker = breakers.pop();
      main_text += text+breaker.label+":\n";
      breaker.counter--;
      if(breaker.counter > 0){breakers.push(breaker);}
      // If breaker was used we can use its number again
      //else{br--;}
   }

   static void break_section_loop(String text){
       main_text += "br label %"+text+br+"\n";
       //   init breaker for loops
       breakers.push(new Breaker(String.valueOf(br), 5));
       br++;
   }

   static void cond_break_loop(String cmpReg){
      Breaker breaker = breakers.pop();
      main_text += "br i1 "+cmpReg+", label %loop_body"+breaker.label+", label %loop_exit"+breaker.label+"\n";
      breaker.counter--;
      if(breaker.counter > 0){breakers.push(breaker);}
   }

   static void break_section(String text){
      Breaker breaker = breakers.pop();
      main_text += "br label %"+text+breaker.label+"\n";
      breaker.counter--;
      breakers.push(breaker);
   }

   // REFACTOR
   static void printf_i32(String id){
      main_text += "%"+reg+" = load i32, i32* %"+id+"\n";
      reg++;
      main_text += "%"+reg+" = call i32 (i8*, ...) @printf(i8* getelementptr inbounds ([4 x i8], [4 x i8]* @strpi, i32 0, i32 0), i32 %"+(reg-1)+")\n";
      reg++;
   }

   // REFACTOR
   static void printf_double(String id){
      main_text += "%"+reg+" = load double, double* %"+id+"\n";
      reg++;
      main_text += "%"+reg+" = call i32 (i8*, ...) @printf(i8* getelementptr inbounds ([4 x i8], [4 x i8]* @strpd, i32 0, i32 0), double %"+(reg-1)+")\n";
      reg++;
   }

   static void printf_bool(String id){
       load_bool(id);
       String register = "%"+(reg-1);
       zext_bool_to_int(register);
       main_text += "%"+reg+" = call i32 (i8*, ...) @printf(i8* getelementptr inbounds ([4 x i8], [4 x i8]* @strpi, i32 0, i32 0), i32 %"+(reg-1)+")\n";
       reg++;

   }

   static void declare_i32(){
      main_text += "%"+reg+" = alloca i32\n";
      reg++;
   }

   static void declare_double(){
      main_text += "%"+reg+" = alloca double\n";
      reg++;
   }

   // REFACTOR
   // This % probably should be changed for scopes
   static void assign_i32(String id, String value){
      main_text += "store i32 "+value+", i32* %"+id+"\n";
   }

   // REFACTOR
   static void assign_double(String id, String value){
      main_text += "store double "+value+", double* %"+id+"\n";
   }


   // REFACTOR
   static void load_i32(String id){
      main_text += "%"+reg+" = load i32, i32* %"+id+"\n";
      reg++;
   }

   // REFACTOR
   static void load_double(String id){
      main_text += "%"+reg+" = load double, double* %"+id+"\n";
      reg++;
   }

   static void add_i32(String val1, String val2){
      main_text += "%"+reg+" = add i32 "+val1+", "+val2+"\n";
      reg++;
   }

   static void add_double(String val1, String val2){
      main_text += "%"+reg+" = fadd double "+val1+", "+val2+"\n";
      reg++;
   }

   static void sub_i32(String val1, String val2){
      main_text += "%"+reg+" = sub i32 "+val1+", "+val2+"\n";
      reg++;
   }

   static void sub_double(String val1, String val2){
      main_text += "%"+reg+" = fsub double "+val1+", "+val2+"\n";
      reg++;
   }

   static void mult_i32(String val1, String val2){
      main_text += "%"+reg+" = mul i32 "+val1+", "+val2+"\n";
      reg++;
   }

   static void mult_double(String val1, String val2){
      main_text += "%"+reg+" = fmul double "+val1+", "+val2+"\n";
      reg++;
   }

   static void div_i32(String val1, String val2){
      main_text += "%"+reg+" = sdiv i32 "+val1+", "+val2+"\n";
      reg++;
   }

   static void div_double(String val1, String val2){
      main_text += "%"+reg+" = fdiv double "+val1+", "+val2+"\n";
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

   // Bool

   static void declare_bool() {
      main_text += "%" + reg + " = alloca i1\n";
      reg++;
   }

   // REFACTOR
   static void assign_bool(String id, String value) {
      main_text += "store i1 " + value + ", i1* %" + id + "\n";
   }

   // REFACTOR
   static void load_bool(String id) {
      main_text += "%" + reg + " = load i1, i1* %" + id + "\n";
      reg++;
   }

   // wczytanie wartości

   // REFACTOR
   static void scanf_i32(String id) {
      main_text += "%"+reg+" = call i32 (i8*, ...) @__isoc99_scanf(i8* getelementptr inbounds ([3 x i8], [3 x i8]* @strs, i32 0, i32 0), i32* %"+id+")\n";
      reg++;
   }

   // REFACTOR
   static void scanf_double(String id) {
      main_text += "%"+reg+" = call i32 (i8*, ...) @__isoc99_scanf(i8* getelementptr inbounds ([4 x i8], [4 x i8]* @strsd, i32 0, i32 0), double* %"+id+")\n";
      reg++;
   }

   // obsługa operatorów porównania dla całkowitych

   static void cmp_i32(String op, String val1, String val2) {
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

   static void cmp_double(String op, String val1, String val2) {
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

   // obsługa null
   // szczerze to nie wiem jak to zaimplemntować
   // dałem obecnie obsługę null jako fałsz

   // REFACTOR
   static void assign_null(String id) {
      main_text += "store i1 0, i1* %" + id + "\n";
   }

   // negacja logiczna

   static void not_bool(String val) {
      main_text += "%" + reg + " = xor i1 " + val + ", 1\n";
      reg++;
   }

   // obsługa wyrażeń logicznych

   // And

   static void and_bool(String val1, String val2) {
      main_text += "%" + reg + " = and i1 " + val1 + ", " + val2 + "\n";
      reg++;
   }

   // Or

   static void or_bool(String val1, String val2) {
      main_text += "%" + reg + " = or i1 " + val1 + ", " + val2 + "\n";
      reg++;
   }

   // liczby ujemne
   // ujemne całkowite

   static void neg_i32(String val) {
      main_text += "%" + reg + " = sub i32 0, " + val + "\n";
      reg++;
   }

   // ujemne rzeczywiste

   static void neg_double(String val) {
      main_text += "%" + reg + " = fsub double 0.0, " + val + "\n";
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
      text += header_text;
      text += "define i32 @main() nounwind{\n";
      text += main_text;
      text += "ret i32 0 }\n";
      return text;
   }

}
