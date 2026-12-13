package lt.callcentre.repository;

import lt.callcentre.model.Call;
import java.util.List;

public interface CallRepository {
    void save(Call call);
    List<Call> getCallsForOperator(int organizationId, String operatorId);
    Call findByIdForOperator(int organizationId, String operatorId, int callId);
    void update(Call call);

    default List<Call> getCallsForOperator(String operatorId) {
        return getCallsForOperator(Call.LEGACY_ORGANIZATION_ID, operatorId);
    }

    default Call findByIdForOperator(String operatorId, int callId) {
        return findByIdForOperator(Call.LEGACY_ORGANIZATION_ID, operatorId, callId);
    }
}
