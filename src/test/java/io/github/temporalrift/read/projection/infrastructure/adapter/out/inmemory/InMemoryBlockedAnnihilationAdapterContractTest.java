package io.github.temporalrift.read.projection.infrastructure.adapter.out.inmemory;

import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.temporalrift.read.contract.BlockedAnnihilationContract;
import io.github.temporalrift.read.projection.domain.port.out.BlockedAnnihilationRepository;
import io.github.temporalrift.read.shared.inmemory.InMemoryDatabase;
import io.github.temporalrift.read.shared.inmemory.InMemoryTransactionManager;

class InMemoryBlockedAnnihilationAdapterContractTest extends BlockedAnnihilationContract {

    private final InMemoryDatabase database = new InMemoryDatabase();
    private final TransactionTemplate transactions = new TransactionTemplate(new InMemoryTransactionManager(database));
    private final BlockedAnnihilationRepository port = new InMemoryBlockedAnnihilationAdapter(database);

    @Override
    protected TransactionOperations transactions() {
        return transactions;
    }

    @Override
    protected BlockedAnnihilationRepository port() {
        return port;
    }
}
