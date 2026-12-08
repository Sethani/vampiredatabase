package nl.sol.vampiredatabase.api;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import nl.sol.vampiredatabase.generated.model.ErrorResponse;
import org.jboss.logging.Logger;

@Provider
public class ApiExceptionMapper implements ExceptionMapper<Throwable> {

  private static final Logger LOG = Logger.getLogger(ApiExceptionMapper.class);

  @Override
  public Response toResponse(Throwable exception) {
    if (exception instanceof WebApplicationException webApplicationException) {
      Object entity = webApplicationException.getResponse().getEntity();
      if (entity != null) {
        return webApplicationException.getResponse();
      }

      return Response.status(webApplicationException.getResponse().getStatus())
          .type(MediaType.APPLICATION_JSON)
          .entity(new ErrorResponse().message(webApplicationException.getMessage()))
          .build();
    }

    LOG.error("Unexpected API failure", exception);
    return Response.serverError()
        .type(MediaType.APPLICATION_JSON)
        .entity(new ErrorResponse().message("Unexpected server error"))
        .build();
  }
}
