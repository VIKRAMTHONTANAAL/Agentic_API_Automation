package utils;

import io.cucumber.plugin.ConcurrentEventListener;
import io.cucumber.plugin.event.*;
import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;

public class MyTestListener implements ConcurrentEventListener {

	private static final Logger LOG = LogManager.getLogger(MyTestListener.class);

	/**
	 * Registers the listener to handle the TestCaseFinished event, which triggers after
	 * each test case execution.
	 *
	 * @param publisher The event publisher used to register the event handler.
	 */
	@Override
	public void setEventPublisher(EventPublisher publisher) {
		publisher.registerHandlerFor(TestCaseFinished.class, this::handleTestCaseFinished);
	}

	/**
	 * Handles the TestCaseFinished event by logging the scenario name and its status.
	 * If an error occurs during the test case, it logs the error details.
	 *
	 * @param event The TestCaseFinished event containing details of the executed test case.
	 */
	private void handleTestCaseFinished(TestCaseFinished event) {
		TestCase testCase = event.getTestCase();
		Result result = event.getResult();
		Status status = result.getStatus();
		Throwable error = result.getError();
		String scenarioName = testCase.getName();		
		if(error != null) {
			LOG.info(error);
		}
		LOG.info("*****************************************************************************************");
		LOG.info("	Scenario: "+scenarioName+" --> "+status.name());
		LOG.info("*****************************************************************************************");
	}
}