package be.voila.widget;

import java.time.LocalDate;

/** Nederlandse teksten, los van de taal van de tablet. */
final class Tekst {
  static final String[] MND = {"jan", "feb", "mrt", "apr", "mei", "jun", "jul", "aug", "sep", "okt", "nov", "dec"};
  private static final String[] MAAND = {"januari", "februari", "maart", "april", "mei", "juni", "juli", "augustus", "september", "oktober", "november", "december"};
  private static final String[] DAG = {"Maandag", "Dinsdag", "Woensdag", "Donderdag", "Vrijdag", "Zaterdag", "Zondag"};
  static String dag(LocalDate d) { return DAG[d.getDayOfWeek().getValue() - 1] + " " + d.getDayOfMonth() + " " + MAAND[d.getMonthValue() - 1]; }
  static String over(int n) {
    if (n < 0) return -n == 1 ? "1 dag te laat" : -n + " dagen te laat";
    return n == 0 ? "vandaag" : n == 1 ? "morgen" : "over " + n + " dagen";
  }
}
