package reposcope.analysis;

import reposcope.domain.Repository;
import reposcope.domain.RiskReport;

/** Strategy for assessing the risk of bringing one branch into another. */
public interface RiskAnalyzer {

    RiskReport analyze(Repository repository, String base, String compare);
}
