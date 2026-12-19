/*
 * Copyright (c) KleinerHacker alias Pfeiffer C Soft 2026.
 * This work is licensed under the Apache License, Version 2.0.
 * You may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, this software is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and limitations.
 */

package org.pcsoft.intellij.plugin.asn1.language.parser;

import com.intellij.lexer.FlexLexer;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.TokenType;

import static org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes.*;

%%

%{
  public _AsnLexer() {
    this((java.io.Reader) null);
  }

  /**
   * Consumes the rest of a (possibly nested) block comment starting directly behind the opening delimiter.
   * The whole comment is returned as ONE token, so the lexer never needs a state beyond the initial one and the
   * editor may restart lexing at any token boundary. An unterminated comment runs to the end of the input.
   */
  private void skipBlockComment() {
    int depth = 1;
    int pos = zzMarkedPos;
    while (pos < zzEndRead && depth > 0) {
      char c = zzBuffer.charAt(pos);
      if (c == '/' && pos + 1 < zzEndRead && zzBuffer.charAt(pos + 1) == '*') {
        depth++;
        pos += 2;
      } else if (c == '*' && pos + 1 < zzEndRead && zzBuffer.charAt(pos + 1) == '/') {
        depth--;
        pos += 2;
      } else {
        pos++;
      }
    }
    zzMarkedPos = pos;
  }
%}

%public
%class _AsnLexer
%implements FlexLexer
%function advance
%type IElementType
%unicode

// Entered directly behind the opening quote of a string, left again at the closing quote (or at the end of the
// input for an unterminated string). Needed so the doubled quote ("") escape can be reported as its own token
// (see STRING_ESCAPE) separately from the surrounding plain text (STRING_TEXT), instead of swallowing the whole
// string into one token.
%state STRING

// Entered directly behind the opening quote of a bit string ('...'B) or an octet string ('...'H), left again at
// the closing quote (with its "B"/"H" suffix, if already typed) or at the end of the input. Like STRING, this
// lets the editor highlight the quote and the content as soon as they are typed, instead of only once the whole
// literal, suffix included, is complete.
%state BINARY

WHITE_SPACE     = [\ \t\r\n\f]+

NUMBER          = [0-9]+
// X.680 clause 20: an unsigned real number, the sign is a separate MINUS token.
REAL_NUMBER     = [0-9]+ "." [0-9]+ (("e"|"E") ("+"|"-")? [0-9]+)?

// X.680 11.2 / 11.3: single hyphens only, no hyphen at the end, never two hyphens in a row
UPPER_REFERENCE = [A-Z] ("-"? [A-Za-z0-9])*
IDENTIFIER      = [a-z] ("-"? [A-Za-z0-9])*

// X.680 12.6: a line comment ends at the next "--" or at the end of the line
LINE_COMMENT    = "--" ([^\r\n\-] | "-" [^\r\n\-])* ("--" | "-")?

// All remaining ASCII punctuation, e.g. ';'. The brackets '[' and ']' of a tag are tokens of their own.
OTHER_SYMBOL    = [!-/:-@\\\^-`{-~]

%%

<YYINITIAL> {
  {WHITE_SPACE}      { return TokenType.WHITE_SPACE; }

  {LINE_COMMENT}     { return LINE_COMMENT; }
  "/*"               { skipBlockComment(); return BLOCK_COMMENT; }
  // X.680 clause 41: a cstring starts here; its content and the "" escape are lexed in the STRING state.
  "\""               { yybegin(STRING); return STRING_START; }
  // X.680 clause 22/23: a bit string or an octet string starts here; its content is lexed in the BINARY state.
  "'"                { yybegin(BINARY); return BINARY_START; }

  "DEFINITIONS"      { return DEFINITIONS; }
  "BEGIN"            { return BEGIN; }
  "END"              { return END; }
  "EXPLICIT"         { return EXPLICIT; }
  "IMPLICIT"         { return IMPLICIT; }
  "AUTOMATIC"        { return AUTOMATIC; }
  "TAGS"             { return TAGS; }
  "EXTENSIBILITY"    { return EXTENSIBILITY; }
  "IMPLIED"          { return IMPLIED; }
  "INSTRUCTIONS"     { return INSTRUCTIONS; }
  "TRUE"             { return TRUE; }
  "FALSE"            { return FALSE; }
  "NULL"             { return NULL_KEYWORD; }
  // X.680 clause 25.1: a SEQUENCE/SET component is either mandatory, OPTIONAL, or carries a DEFAULT value. Both
  // are dedicated tokens, unlike e.g. SEQUENCE/SET/CHOICE themselves (see AsnParserUtil.isStructuredKeyword): a
  // component's type is parsed through the same greedy "one or more UPPER_REFERENCE" phrase as every other
  // builtin type, so OPTIONAL/DEFAULT must stop that phrase rather than being swallowed into it.
  "OPTIONAL"         { return OPTIONAL_KEYWORD; }
  "DEFAULT"          { return DEFAULT_KEYWORD; }
  // X.680 clauses 25/27: "SEQUENCE OF" and "SET OF". A dedicated token, so it ends the type phrase in front of it and
  // the element type behind it is parsed as an ordinary type notation.
  "OF"               { return OF_KEYWORD; }
  // X.680 clause 30.1: the classes of a tag, e.g. [APPLICATION 5]. Reserved words, so they never become part of a
  // type phrase.
  "UNIVERSAL"        { return UNIVERSAL_KEYWORD; }
  "APPLICATION"      { return APPLICATION_KEYWORD; }
  "PRIVATE"          { return PRIVATE_KEYWORD; }
  // X.680 clauses 49 to 51 and X.682: the keywords of constraints. All of them are reserved words, so a type phrase
  // ends in front of them.
  "SIZE"               { return SIZE_KEYWORD; }
  "FROM"               { return FROM_KEYWORD; }
  "PATTERN"            { return PATTERN_KEYWORD; }
  "SETTINGS"           { return SETTINGS_KEYWORD; }
  "INCLUDES"           { return INCLUDES_KEYWORD; }
  "WITH"               { return WITH_KEYWORD; }
  "COMPONENT"          { return COMPONENT_KEYWORD; }
  "COMPONENTS"         { return COMPONENTS_KEYWORD; }
  "PRESENT"            { return PRESENT_KEYWORD; }
  "ABSENT"             { return ABSENT_KEYWORD; }
  "MIN"                { return MIN_KEYWORD; }
  "MAX"                { return MAX_KEYWORD; }
  "UNION"              { return UNION_KEYWORD; }
  "INTERSECTION"       { return INTERSECTION_KEYWORD; }
  "EXCEPT"             { return EXCEPT_KEYWORD; }
  "ALL"                { return ALL_KEYWORD; }
  "CONTAINING"         { return CONTAINING_KEYWORD; }
  "ENCODED"            { return ENCODED_KEYWORD; }
  "BY"                 { return BY_KEYWORD; }
  "CONSTRAINED"        { return CONSTRAINED_KEYWORD; }
  "PLUS-INFINITY"      { return PLUS_INFINITY; }
  "MINUS-INFINITY"     { return MINUS_INFINITY; }
  "NOT-A-NUMBER"       { return NOT_A_NUMBER; }

  "::="              { return ASSIGN; }
  "::"               { return BAD_CHARACTER; }
  "{"                { return LBRACE; }
  "}"                { return RBRACE; }
  "("                { return LPAREN; }
  ")"                { return RPAREN; }
  // X.680 clause 30.1: the brackets around a tag, e.g. [APPLICATION 5].
  "["                { return LBRACKET; }
  "]"                { return RBRACKET; }
  "-"                { return MINUS; }
  ","                { return COMMA; }
  // X.680 clause 29.6: separates a CHOICE value's chosen alternative from its value, e.g. telephone: "...".
  ":"                { return COLON; }
  // X.680 clauses 49 to 53: the symbols of constraints.
  "..."                { return ELLIPSIS; }
  ".."                 { return RANGE; }
  "|"                  { return PIPE; }
  "^"                  { return CARET; }
  "<"                  { return LESS; }
  "!"                  { return EXCLAMATION; }

  // X.681: the ampersand that starts the name of a field of an information object class, e.g. &code or &Type. Its own
  // token, so a field is told apart from every other name; the case of the word behind it is not interpreted here.
  "&"                  { return AMPERSAND; }
  // X.681 clauses 9 and 10: the keywords of an information object class assignment, e.g.
  // "OPERATION ::= CLASS { &code INTEGER UNIQUE } WITH SYNTAX { CODE &code }". Reserved words, so they never become
  // part of a type phrase.
  "CLASS"              { return CLASS_KEYWORD; }
  "UNIQUE"             { return UNIQUE_KEYWORD; }
  "SYNTAX"             { return SYNTAX_KEYWORD; }
  // X.681 clause 14: separates an information object class or object from the field written behind it, e.g. the
  // "." of "OPERATION.&ArgumentType". Its own token rather than part of OTHER_SYMBOL, so it is told apart from every
  // other punctuation; tried before REAL_NUMBER cannot apply, so a lone "." never becomes part of a number.
  "."                  { return DOT; }
  // X.682 clause 12.1: starts a relational ("at") reference to a sibling component inside a table constraint, e.g.
  // the "@" of "{@operationCode}". Its own token for the same reason as DOT.
  "@"                  { return AT_SIGN; }

  {REAL_NUMBER}      { return REAL_NUMBER; }
  {NUMBER}           { return NUMBER; }
  {UPPER_REFERENCE}  { return UPPER_REFERENCE; }
  {IDENTIFIER}       { return IDENTIFIER; }
  {OTHER_SYMBOL}     { return OTHER_SYMBOL; }

  // Catch-all: the lexer is total and never fails, whatever the input looks like.
  [^]                { return BAD_CHARACTER; }
}

<STRING> {
  // The escaped literal quote, highlighted separately from the plain text around it.
  "\"\""             { return STRING_ESCAPE; }
  "\""               { yybegin(YYINITIAL); return STRING_END; }
  // Any run of text up to the next quote; at the end of the input this also covers an unterminated string.
  [^\"]+             { return STRING_TEXT; }
}

<BINARY> {
  // The closing quote, with its "B" (bit string) or "H" (octet string) suffix if it has been typed already;
  // without it, this is still the end of the literal as far as the lexer is concerned, tolerated the same way as
  // every other incomplete construct. Bit string and octet string values are not distinguished any further once
  // past the lexer, see BINARY_VALUE.
  "'" ("B"|"H")?     { yybegin(YYINITIAL); return BINARY_END; }
  // Any run of text up to the next quote; at the end of the input this also covers an unterminated literal.
  [^']+              { return BINARY_TEXT; }
}
