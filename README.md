# jfik
TODOLang
# Krótka instrukcja obsługi Maven:

## Generacja Lexera i Parsera ANTLR

1. Z prawego paska wybierz symbol maven i wybierz opcję **"Reload all maven projects"**
2. Wygeneruj pliki: `mvn generate-sources`
3. Maven wygeneruje pliki w sciezce: *target/generate-sources/antlr4/*

> Jeżeli opcja 2. nie działa, wpisz `mvn compile`.

## Sprawienie by IntelliJ rozpoznawał wygenerowany kod

1. Wejdz w opcje projektu: **File -> Project Structure -> Modules**
2. Wybierz folder z wygenerowanymi plikami i wybierz opcję **Source** z paska na górze.
3. Kliknij na dole **apply** by zapisać zmiany.

## Resetowanie plików generowanych z Maven
W momencie zmiany ułożenia drzewa *.g4* (co bedzie sie dzialo czesto), trzeba od nowa wygenerowac pliki ANTLR.
1. Wykonaj `mvn clean` by usunac wszystkie wygenerowane pliki.
2. Powtórz poprzednie procedury.
