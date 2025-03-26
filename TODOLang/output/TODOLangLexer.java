// Generated from TODOLang.g4 by ANTLR 4.13.1
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.TokenStream;
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.atn.*;
import org.antlr.v4.runtime.dfa.DFA;
import org.antlr.v4.runtime.misc.*;

@SuppressWarnings({"all", "warnings", "unchecked", "unused", "cast", "CheckReturnValue", "this-escape"})
public class TODOLangLexer extends Lexer {
	static { RuntimeMetaData.checkVersion("4.13.1", RuntimeMetaData.VERSION); }

	protected static final DFA[] _decisionToDFA;
	protected static final PredictionContextCache _sharedContextCache =
		new PredictionContextCache();
	public static final int
		T__0=1, T__1=2, T__2=3, WRITE=4, READ=5, TOINT=6, TOREAL=7, ID=8, ADD=9, 
		SUB=10, MULT=11, DIV=12, NEWLINE=13, REAL=14, INT=15, WS=16;
	public static String[] channelNames = {
		"DEFAULT_TOKEN_CHANNEL", "HIDDEN"
	};

	public static String[] modeNames = {
		"DEFAULT_MODE"
	};

	private static String[] makeRuleNames() {
		return new String[] {
			"T__0", "T__1", "T__2", "WRITE", "READ", "TOINT", "TOREAL", "ID", "ADD", 
			"SUB", "MULT", "DIV", "NEWLINE", "REAL", "INT", "WS"
		};
	}
	public static final String[] ruleNames = makeRuleNames();

	private static String[] makeLiteralNames() {
		return new String[] {
			null, "'='", "'('", "')'", "'TODOwrite'", "'TODOread'", "'(TODOint)'", 
			"'(TODOreal)'", null, "'+'", "'-'", "'*'", "'/'"
		};
	}
	private static final String[] _LITERAL_NAMES = makeLiteralNames();
	private static String[] makeSymbolicNames() {
		return new String[] {
			null, null, null, null, "WRITE", "READ", "TOINT", "TOREAL", "ID", "ADD", 
			"SUB", "MULT", "DIV", "NEWLINE", "REAL", "INT", "WS"
		};
	}
	private static final String[] _SYMBOLIC_NAMES = makeSymbolicNames();
	public static final Vocabulary VOCABULARY = new VocabularyImpl(_LITERAL_NAMES, _SYMBOLIC_NAMES);

	/**
	 * @deprecated Use {@link #VOCABULARY} instead.
	 */
	@Deprecated
	public static final String[] tokenNames;
	static {
		tokenNames = new String[_SYMBOLIC_NAMES.length];
		for (int i = 0; i < tokenNames.length; i++) {
			tokenNames[i] = VOCABULARY.getLiteralName(i);
			if (tokenNames[i] == null) {
				tokenNames[i] = VOCABULARY.getSymbolicName(i);
			}

			if (tokenNames[i] == null) {
				tokenNames[i] = "<INVALID>";
			}
		}
	}

	@Override
	@Deprecated
	public String[] getTokenNames() {
		return tokenNames;
	}

	@Override

	public Vocabulary getVocabulary() {
		return VOCABULARY;
	}


	public TODOLangLexer(CharStream input) {
		super(input);
		_interp = new LexerATNSimulator(this,_ATN,_decisionToDFA,_sharedContextCache);
	}

	@Override
	public String getGrammarFileName() { return "TODOLang.g4"; }

	@Override
	public String[] getRuleNames() { return ruleNames; }

	@Override
	public String getSerializedATN() { return _serializedATN; }

	@Override
	public String[] getChannelNames() { return channelNames; }

	@Override
	public String[] getModeNames() { return modeNames; }

	@Override
	public ATN getATN() { return _ATN; }

	public static final String _serializedATN =
		"\u0004\u0000\u0010x\u0006\uffff\uffff\u0002\u0000\u0007\u0000\u0002\u0001"+
		"\u0007\u0001\u0002\u0002\u0007\u0002\u0002\u0003\u0007\u0003\u0002\u0004"+
		"\u0007\u0004\u0002\u0005\u0007\u0005\u0002\u0006\u0007\u0006\u0002\u0007"+
		"\u0007\u0007\u0002\b\u0007\b\u0002\t\u0007\t\u0002\n\u0007\n\u0002\u000b"+
		"\u0007\u000b\u0002\f\u0007\f\u0002\r\u0007\r\u0002\u000e\u0007\u000e\u0002"+
		"\u000f\u0007\u000f\u0001\u0000\u0001\u0000\u0001\u0001\u0001\u0001\u0001"+
		"\u0002\u0001\u0002\u0001\u0003\u0001\u0003\u0001\u0003\u0001\u0003\u0001"+
		"\u0003\u0001\u0003\u0001\u0003\u0001\u0003\u0001\u0003\u0001\u0003\u0001"+
		"\u0004\u0001\u0004\u0001\u0004\u0001\u0004\u0001\u0004\u0001\u0004\u0001"+
		"\u0004\u0001\u0004\u0001\u0004\u0001\u0005\u0001\u0005\u0001\u0005\u0001"+
		"\u0005\u0001\u0005\u0001\u0005\u0001\u0005\u0001\u0005\u0001\u0005\u0001"+
		"\u0005\u0001\u0006\u0001\u0006\u0001\u0006\u0001\u0006\u0001\u0006\u0001"+
		"\u0006\u0001\u0006\u0001\u0006\u0001\u0006\u0001\u0006\u0001\u0006\u0001"+
		"\u0007\u0004\u0007Q\b\u0007\u000b\u0007\f\u0007R\u0001\b\u0001\b\u0001"+
		"\t\u0001\t\u0001\n\u0001\n\u0001\u000b\u0001\u000b\u0001\f\u0004\f^\b"+
		"\f\u000b\f\f\f_\u0001\r\u0004\rc\b\r\u000b\r\f\rd\u0001\r\u0001\r\u0004"+
		"\ri\b\r\u000b\r\f\rj\u0001\u000e\u0004\u000en\b\u000e\u000b\u000e\f\u000e"+
		"o\u0001\u000f\u0004\u000fs\b\u000f\u000b\u000f\f\u000ft\u0001\u000f\u0001"+
		"\u000f\u0000\u0000\u0010\u0001\u0001\u0003\u0002\u0005\u0003\u0007\u0004"+
		"\t\u0005\u000b\u0006\r\u0007\u000f\b\u0011\t\u0013\n\u0015\u000b\u0017"+
		"\f\u0019\r\u001b\u000e\u001d\u000f\u001f\u0010\u0001\u0000\u0004\u0002"+
		"\u0000AZaz\u0002\u0000\n\n\r\r\u0001\u000009\u0002\u0000\t\t  }\u0000"+
		"\u0001\u0001\u0000\u0000\u0000\u0000\u0003\u0001\u0000\u0000\u0000\u0000"+
		"\u0005\u0001\u0000\u0000\u0000\u0000\u0007\u0001\u0000\u0000\u0000\u0000"+
		"\t\u0001\u0000\u0000\u0000\u0000\u000b\u0001\u0000\u0000\u0000\u0000\r"+
		"\u0001\u0000\u0000\u0000\u0000\u000f\u0001\u0000\u0000\u0000\u0000\u0011"+
		"\u0001\u0000\u0000\u0000\u0000\u0013\u0001\u0000\u0000\u0000\u0000\u0015"+
		"\u0001\u0000\u0000\u0000\u0000\u0017\u0001\u0000\u0000\u0000\u0000\u0019"+
		"\u0001\u0000\u0000\u0000\u0000\u001b\u0001\u0000\u0000\u0000\u0000\u001d"+
		"\u0001\u0000\u0000\u0000\u0000\u001f\u0001\u0000\u0000\u0000\u0001!\u0001"+
		"\u0000\u0000\u0000\u0003#\u0001\u0000\u0000\u0000\u0005%\u0001\u0000\u0000"+
		"\u0000\u0007\'\u0001\u0000\u0000\u0000\t1\u0001\u0000\u0000\u0000\u000b"+
		":\u0001\u0000\u0000\u0000\rD\u0001\u0000\u0000\u0000\u000fP\u0001\u0000"+
		"\u0000\u0000\u0011T\u0001\u0000\u0000\u0000\u0013V\u0001\u0000\u0000\u0000"+
		"\u0015X\u0001\u0000\u0000\u0000\u0017Z\u0001\u0000\u0000\u0000\u0019]"+
		"\u0001\u0000\u0000\u0000\u001bb\u0001\u0000\u0000\u0000\u001dm\u0001\u0000"+
		"\u0000\u0000\u001fr\u0001\u0000\u0000\u0000!\"\u0005=\u0000\u0000\"\u0002"+
		"\u0001\u0000\u0000\u0000#$\u0005(\u0000\u0000$\u0004\u0001\u0000\u0000"+
		"\u0000%&\u0005)\u0000\u0000&\u0006\u0001\u0000\u0000\u0000\'(\u0005T\u0000"+
		"\u0000()\u0005O\u0000\u0000)*\u0005D\u0000\u0000*+\u0005O\u0000\u0000"+
		"+,\u0005w\u0000\u0000,-\u0005r\u0000\u0000-.\u0005i\u0000\u0000./\u0005"+
		"t\u0000\u0000/0\u0005e\u0000\u00000\b\u0001\u0000\u0000\u000012\u0005"+
		"T\u0000\u000023\u0005O\u0000\u000034\u0005D\u0000\u000045\u0005O\u0000"+
		"\u000056\u0005r\u0000\u000067\u0005e\u0000\u000078\u0005a\u0000\u0000"+
		"89\u0005d\u0000\u00009\n\u0001\u0000\u0000\u0000:;\u0005(\u0000\u0000"+
		";<\u0005T\u0000\u0000<=\u0005O\u0000\u0000=>\u0005D\u0000\u0000>?\u0005"+
		"O\u0000\u0000?@\u0005i\u0000\u0000@A\u0005n\u0000\u0000AB\u0005t\u0000"+
		"\u0000BC\u0005)\u0000\u0000C\f\u0001\u0000\u0000\u0000DE\u0005(\u0000"+
		"\u0000EF\u0005T\u0000\u0000FG\u0005O\u0000\u0000GH\u0005D\u0000\u0000"+
		"HI\u0005O\u0000\u0000IJ\u0005r\u0000\u0000JK\u0005e\u0000\u0000KL\u0005"+
		"a\u0000\u0000LM\u0005l\u0000\u0000MN\u0005)\u0000\u0000N\u000e\u0001\u0000"+
		"\u0000\u0000OQ\u0007\u0000\u0000\u0000PO\u0001\u0000\u0000\u0000QR\u0001"+
		"\u0000\u0000\u0000RP\u0001\u0000\u0000\u0000RS\u0001\u0000\u0000\u0000"+
		"S\u0010\u0001\u0000\u0000\u0000TU\u0005+\u0000\u0000U\u0012\u0001\u0000"+
		"\u0000\u0000VW\u0005-\u0000\u0000W\u0014\u0001\u0000\u0000\u0000XY\u0005"+
		"*\u0000\u0000Y\u0016\u0001\u0000\u0000\u0000Z[\u0005/\u0000\u0000[\u0018"+
		"\u0001\u0000\u0000\u0000\\^\u0007\u0001\u0000\u0000]\\\u0001\u0000\u0000"+
		"\u0000^_\u0001\u0000\u0000\u0000_]\u0001\u0000\u0000\u0000_`\u0001\u0000"+
		"\u0000\u0000`\u001a\u0001\u0000\u0000\u0000ac\u0007\u0002\u0000\u0000"+
		"ba\u0001\u0000\u0000\u0000cd\u0001\u0000\u0000\u0000db\u0001\u0000\u0000"+
		"\u0000de\u0001\u0000\u0000\u0000ef\u0001\u0000\u0000\u0000fh\u0005.\u0000"+
		"\u0000gi\u0007\u0002\u0000\u0000hg\u0001\u0000\u0000\u0000ij\u0001\u0000"+
		"\u0000\u0000jh\u0001\u0000\u0000\u0000jk\u0001\u0000\u0000\u0000k\u001c"+
		"\u0001\u0000\u0000\u0000ln\u0007\u0002\u0000\u0000ml\u0001\u0000\u0000"+
		"\u0000no\u0001\u0000\u0000\u0000om\u0001\u0000\u0000\u0000op\u0001\u0000"+
		"\u0000\u0000p\u001e\u0001\u0000\u0000\u0000qs\u0007\u0003\u0000\u0000"+
		"rq\u0001\u0000\u0000\u0000st\u0001\u0000\u0000\u0000tr\u0001\u0000\u0000"+
		"\u0000tu\u0001\u0000\u0000\u0000uv\u0001\u0000\u0000\u0000vw\u0006\u000f"+
		"\u0000\u0000w \u0001\u0000\u0000\u0000\u0007\u0000R_djot\u0001\u0006\u0000"+
		"\u0000";
	public static final ATN _ATN =
		new ATNDeserializer().deserialize(_serializedATN.toCharArray());
	static {
		_decisionToDFA = new DFA[_ATN.getNumberOfDecisions()];
		for (int i = 0; i < _ATN.getNumberOfDecisions(); i++) {
			_decisionToDFA[i] = new DFA(_ATN.getDecisionState(i), i);
		}
	}
}