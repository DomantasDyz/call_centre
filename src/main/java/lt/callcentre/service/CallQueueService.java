package lt.callcentre.service;

import lt.callcentre.model.Call;
import lt.callcentre.model.CallStatus;
import lt.callcentre.repository.CallRepository;

import java.util.ArrayList;
import java.util.List;

public class CallQueueService {
    private final CallRepository repository;

    public CallQueueService(CallRepository repository) {
        this.repository = repository;
    }

    public void addCall(Call call) {
        repository.save(call);
    }

    public List<Call> getCalls(String operatorId) {
        return getCalls(Call.LEGACY_ORGANIZATION_ID, operatorId);
    }

    public List<Call> getCalls(int organizationId, String operatorId) {
        return repository.getCallsForOperator(organizationId, operatorId);
    }

    // II etapo CLI elgesys išlieka toks pats: vienas aktyvus skambutis operatoriui.
    public Call takeNextCall(String operatorId) {
        try {
            return takeNextCall(Call.LEGACY_ORGANIZATION_ID, operatorId, 1);
        } catch (IllegalStateException exception) {
            if ("Šis operatorius pasiekė aktyvių skambučių limitą!".equals(exception.getMessage())) {
                throw new IllegalStateException("Šis operatorius jau turi aktyvų skambutį!");
            }
            throw exception;
        }
    }

    public Call takeNextCall(int organizationId, String operatorId, int maxActiveCallsPerOperator) {
        if (maxActiveCallsPerOperator < 1) {
            throw new IllegalArgumentException("Aktyvių skambučių limitas turi būti bent 1.");
        }

        List<Call> operatorCalls = repository.getCallsForOperator(organizationId, operatorId);

        int activeCalls = 0;
        for (Call call : operatorCalls) {
            if (call.getStatus() == CallStatus.ACTIVE) {
                activeCalls++;
            }
        }

        if (activeCalls >= maxActiveCallsPerOperator) {
            throw new IllegalStateException("Šis operatorius pasiekė aktyvių skambučių limitą!");
        }

        List<Call> waitingCalls = new ArrayList<>();
        for (Call call : operatorCalls) {
            if (call.getStatus() == CallStatus.WAITING) {
                waitingCalls.add(call);
            }
        }

        if (waitingCalls.isEmpty()) {
            throw new IllegalStateException("Nėra nepakeltų skambučių!");
        }

        // II etapo VIP logika nekeičiama: VIP pirmiau, tarp vienodo prioriteto - seniausias.
        Call selected = null;
        for (Call call : waitingCalls) {
            if (selected == null) {
                selected = call;
                continue;
            }

            if (call.isVip() && !selected.isVip()) {
                selected = call;
            } else if (call.isVip() == selected.isVip()
                    && call.getCreatedAt().isBefore(selected.getCreatedAt())) {
                selected = call;
            }
        }

        selected.setStatus(CallStatus.ACTIVE);
        repository.update(selected);
        return selected;
    }

    public Call endActiveCall(String operatorId) {
        return endActiveCall(Call.LEGACY_ORGANIZATION_ID, operatorId);
    }

    public Call endActiveCall(int organizationId, String operatorId) {
        List<Call> operatorCalls = repository.getCallsForOperator(organizationId, operatorId);

        for (Call call : operatorCalls) {
            if (call.getStatus() == CallStatus.ACTIVE) {
                call.setStatus(CallStatus.COMPLETED);
                repository.update(call);
                return call;
            }
        }

        throw new IllegalStateException("Šiuo metu nėra jokių aktyvių skambučių!");
    }

    public void setVip(String operatorId, int callId, boolean vip) {
        setVip(Call.LEGACY_ORGANIZATION_ID, operatorId, callId, vip);
    }

    public void setVip(int organizationId, String operatorId, int callId, boolean vip) {
        Call call = repository.findByIdForOperator(organizationId, operatorId, callId);

        if (call == null) {
            throw new IllegalArgumentException("Skambučio tokiu ID šiam operatoriui priskirta nėra!");
        }

        if (call.isVip() == vip) {
            return;
        }

        call.setVip(vip);
        repository.update(call);
    }
}
