package com.checkout.payment.gateway.logging;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.IThrowableProxy;
import com.checkout.payment.gateway.exception.BankException;

public class BankStackTraceConverter extends ThrowableProxyConverter {

  @Override
  protected String throwableProxyToString(IThrowableProxy error) {
    if (!BankException.class.getName().equals(error.getClassName())) {
      return super.throwableProxyToString(error);
    }

    // HTTP and JSON exception messages can contain raw bank responses.
    StringBuilder trace = new StringBuilder();
    for (IThrowableProxy cause = error; cause != null; cause = cause.getCause()) {
      if (cause != error) {
        trace.append("Caused by: ");
      }
      trace.append(cause.getClassName()).append('\n');
      subjoinSTEPArray(trace, 1, cause);
    }
    return trace.toString();
  }
}
