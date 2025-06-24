# TODOLang

A compiled programming language with ANTLR-based frontend and LLVM backend.

> **⚠️ Note**: This is an experimental language implementation developed for educational purposes. The language is not production-ready and may contain bugs, incomplete features, and limitations. Use at your own discretion.

## Overview

TODOLang is a statically-typed programming language that compiles to LLVM IR. It features a clean syntax, strong type system, and support for structures, functions, arrays, and control flow.

## Features

- **Strong typing** with explicit type conversions
- **Functions** with parameters and return values
- **Structures** for data organization
- **Arrays** with bounds checking
- **Control flow** (if/else, loops)
- **I/O operations** (print, read)
- **Variable scoping** with proper shadowing
- **LLVM backend** for optimization and native code generation

## Quick Start

### Prerequisites

- Java 8+
- ANTLR 4
- LLVM toolchain

### Building

```bash
mvn clean
mvn generate-sources
mvn compile
```

## Language Syntax

### Basic Types

```todo
TODOint x = 42;
TODOdouble y = 3.14;
TODOfloat32 z = 1.5f;
TODObool flag = true;
TODOstring text = "hello";
```

### Functions

```todo
TODOint add(TODOint a, TODOint b) {
    TODOreturn a + b;
}

TODOint main() {
    TODOint result = add(5, 3);
    TODOprint result;
    TODOreturn 0;
}
```

### Structures

```todo
TODOstruct Point {
    TODOint x;
    TODOint y;
};

Point p;
p.x = 10;
p.y = 20;
```

### Arrays

```todo
TODOint[5] numbers = {1, 2, 3, 4, 5};
numbers[0] = 99;
TODOprint numbers[0];
```

### Control Flow

```todo
TODOif (x > 0) {
    TODOprint x;
} TODOelse {
    TODOprint 0;
}

TODOloop(10) {
    TODOprint x;
}
```

### I/O Operations

```todo
TODOint value;
TODOread value;    // read from stdin
TODOprint value;   // write to stdout
```

## Architecture

```
Source Code (.todo) → ANTLR Parser → AST → Semantic Analysis → LLVM IR → Native Code
```

| Component | Description |
|-----------|-------------|
| **TODOLang.g4** | ANTLR grammar definition |
| **LLVMActions.java** | Semantic analysis and AST walker |
| **LLVMGenerator.java** | LLVM IR code generation |

## Examples

See the `test/` directory for comprehensive examples:

- **Basic operations**: `testPrint.todo`, `testReadValue.todo`
- **Arithmetic**: `testMultiply.todo`, `testUnaryAddMult.todo`
- **Control flow**: `testIf.todo`, `testLoop.todo`
- **Type casting**: `testCast.todo`, `testBoolToDouble.todo`
- **Functions**: `multipleFunc.todo`, `functionScopeTest.todo`
- **Structures**: `structBasicTest.todo`

## Type System

| Type | Description | Example |
|------|-------------|---------|
| `TODOint` | 32-bit signed integer | `42` |
| `TODOdouble` | 64-bit floating point | `3.14` |
| `TODOfloat32` | 32-bit floating point | `1.5f` |
| `TODObool` | Boolean value | `true`, `false` |
| `TODOstring` | String literal | `"hello"` |
| `TODOvoid` | Void (functions only) | - |

### Type Conversions

```todo
TODOdouble x = 5.0;
TODOint y = (TODOint)x;        // explicit cast
TODObool b = false;
TODOdouble d = (TODOdouble)b;  // bool to double
```

## Operators

| Category | Operators |
|----------|-----------|
| Arithmetic | `+`, `-`, `*`, `/`, unary `-` |
| Comparison | `==`, `!=`, `<`, `>`, `<=`, `>=` |
| Logical | `&&`, `\|\|`, `^`, `!` |

## Comments

```todo
/todo Single line comment

/TODO
Multi-line
comment
TODO/
```

## Authors

- **Einhartd**
- **AMantiuk**

## Development

TODOLang serves as an educational compiler implementation demonstrating:
- ANTLR grammar design
- AST-based semantic analysis
- LLVM IR generation
- Type system implementation
- Symbol table management

# Maven Setup Instructions

## Generating ANTLR Lexer and Parser

### Initial Setup
1. **Clean previous builds**: `mvn clean`
2. **Generate ANTLR files**: `mvn generate-sources`
3. **Compile the project**: `mvn compile`

Maven will generate the ANTLR files in the following directory:
```
target/generated-sources/antlr4/
```

> **Note**: If `mvn generate-sources` doesn't work, try running `mvn compile` directly.

## IDE Configuration

### IntelliJ IDEA
1. Open **File → Project Structure → Modules**
2. Navigate to the generated sources folder: `target/generated-sources/antlr4/`
3. Right-click the folder and select **Mark Directory as → Generated Sources Root**
4. Click **Apply** to save changes

### Eclipse
1. Right-click on your project → **Properties**
2. Go to **Java Build Path → Source**
3. Click **Add Folder** and select `target/generated-sources/antlr4/`
4. Click **Apply and Close**

### VS Code
1. Ensure the generated sources directory is not excluded in your `.gitignore` or workspace settings
2. The Java extension should automatically recognize the generated sources
3. If needed, add the path to your `java.project.sourcePaths` in settings

## Important Notes

- **Always run `mvn clean`** before regenerating sources when you modify `.g4` grammar files
- **Ensure generated sources are not excluded** from your IDE's source paths
- The complete regeneration workflow is:
  ```bash
  mvn clean
  mvn generate-sources
  mvn compile
  ```

## Regenerating After Grammar Changes

Whenever you modify your `*.g4` grammar files (which will happen frequently during development):

1. **Clean existing generated files**: `mvn clean`
2. **Regenerate sources**: `mvn generate-sources`
3. **Recompile**: `mvn compile`
4. **Refresh your IDE** to recognize the new generated files

This ensures that your parser and lexer are always in sync with your grammar definitions.
