package edu.hm.dako.ecommerce;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

//@Testcontainers
@Disabled
public class BlockchainServiceTest {

    private static BlockchainService blockchainService;

    /**
     * @Container static final GenericContainer clientEthereum = new GenericContainer("ethereum/client-go")
     * .withCommand("--dev", "--http", "--http.corsdomain=*", "--http.addr=0.0.0.0"
     * , "--http.api=personal,web3,eth", " --allow-insecure-unlock"
     * ).withExposedPorts(8545, 30303).withStartupTimeout(Duration.ofMinutes(2));
     **/


    @BeforeAll
    static void blockChainServiceInit() throws Exception {
        blockchainService = new BlockchainService();
        blockchainService.setWeb3jInstance(new Web3jClientProducer().web3j());
        blockchainService.init();
    }

    @Test
    public void testCreateNewPersonalAccount() throws Exception {
        String accountID = blockchainService.createNewAccountAndGetID();
        Assertions.assertNotNull(accountID);
        Assertions.assertEquals(BigInteger.valueOf(BlockchainService.INITIAL_ETHER), blockchainService.getAccountBalance(accountID));
    }

    @Test
    public void testInitEtherFromDevAccount() throws Exception {
        blockchainService.initEtherFromDevAccount(blockchainService.getWebShopWalletAccountID());

        Assertions.assertEquals(BigInteger.valueOf(BlockchainService.INITIAL_ETHER), blockchainService.getAccountBalance(blockchainService.getWebShopWalletAccountID()));
    }

    @Test
    public void testTransferBetweenAccounts() throws Exception {
        String accountID = blockchainService.createNewAccountAndGetID();

        BlockchainTransaction bt = new BlockchainTransaction();
        bt.setFromAccountAddress(accountID);
        bt.setToAccountAddress(blockchainService.getWebShopWalletAccountID());
        long value = 1;
        bt.setValue(value);

        BigInteger webShopBalanceBefore = blockchainService.getAccountBalance(blockchainService.getWebShopWalletAccountID());
        boolean success = blockchainService.process(bt);

        Assertions.assertTrue(success);

        BigInteger webShopBalanceAfter = blockchainService.getAccountBalance(blockchainService.getWebShopWalletAccountID());

        Assertions.assertEquals(webShopBalanceBefore.intValue() + value, webShopBalanceAfter.intValue());
    }

}
