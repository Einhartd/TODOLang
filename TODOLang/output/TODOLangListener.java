// Generated from TODOLang.g4 by ANTLR 4.13.1
import org.antlr.v4.runtime.tree.ParseTreeListener;

/**
 * This interface defines a complete listener for a parse tree produced by
 * {@link TODOLangParser}.
 */
public interface TODOLangListener extends ParseTreeListener {
	/**
	 * Enter a parse tree produced by {@link TODOLangParser#prog}.
	 * @param ctx the parse tree
	 */
	void enterProg(TODOLangParser.ProgContext ctx);
	/**
	 * Exit a parse tree produced by {@link TODOLangParser#prog}.
	 * @param ctx the parse tree
	 */
	void exitProg(TODOLangParser.ProgContext ctx);
	/**
	 * Enter a parse tree produced by {@link TODOLangParser#stat}.
	 * @param ctx the parse tree
	 */
	void enterStat(TODOLangParser.StatContext ctx);
	/**
	 * Exit a parse tree produced by {@link TODOLangParser#stat}.
	 * @param ctx the parse tree
	 */
	void exitStat(TODOLangParser.StatContext ctx);
	/**
	 * Enter a parse tree produced by {@link TODOLangParser#expr0}.
	 * @param ctx the parse tree
	 */
	void enterExpr0(TODOLangParser.Expr0Context ctx);
	/**
	 * Exit a parse tree produced by {@link TODOLangParser#expr0}.
	 * @param ctx the parse tree
	 */
	void exitExpr0(TODOLangParser.Expr0Context ctx);
	/**
	 * Enter a parse tree produced by {@link TODOLangParser#expr1}.
	 * @param ctx the parse tree
	 */
	void enterExpr1(TODOLangParser.Expr1Context ctx);
	/**
	 * Exit a parse tree produced by {@link TODOLangParser#expr1}.
	 * @param ctx the parse tree
	 */
	void exitExpr1(TODOLangParser.Expr1Context ctx);
	/**
	 * Enter a parse tree produced by {@link TODOLangParser#expr2}.
	 * @param ctx the parse tree
	 */
	void enterExpr2(TODOLangParser.Expr2Context ctx);
	/**
	 * Exit a parse tree produced by {@link TODOLangParser#expr2}.
	 * @param ctx the parse tree
	 */
	void exitExpr2(TODOLangParser.Expr2Context ctx);
}