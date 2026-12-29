package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.event.model.AnnualAttendanceOverview;
import nl.sol.vampiredatabase.event.service.AnnualAttendanceService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Authenticated
@Path("/api/event/attendance-overview")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Event")
public class AnnualAttendanceResource {
  @GET
  @Path("/csv")
  @Produces("text/csv")
  public Response csv(@QueryParam("domainId") UUID domainId, @QueryParam("year") Integer year) {
    try {
      var report =
          attendance.export(
              auth.activeAuthenticatedUser(jwt),
              domainId,
              year == null ? LocalDate.now().getYear() : year);
      StreamingOutput body =
          output ->
              nl.sol.vampiredatabase.event.service.AnnualAttendanceCsv.write(
                  report, new OutputStreamWriter(output, StandardCharsets.UTF_8));
      return Response.ok(body, "text/csv;charset=UTF-8")
          .header(
              "Content-Disposition",
              "attachment; filename=\"attendance-" + report.year() + "-" + domainId + ".csv\"")
          .header("Cache-Control", "no-store")
          .build();
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  private final AuthService auth;
  private final JsonWebToken jwt;
  private final AnnualAttendanceService attendance;

  public AnnualAttendanceResource(
      AuthService auth, JsonWebToken jwt, AnnualAttendanceService attendance) {
    this.auth = auth;
    this.jwt = jwt;
    this.attendance = attendance;
  }

  @GET
  public AnnualAttendanceOverview overview(
      @QueryParam("domainId") UUID domainId,
      @QueryParam("year") Integer year,
      @QueryParam("page") Integer page,
      @QueryParam("size") Integer size) {
    try {
      return attendance.overview(
          auth.activeAuthenticatedUser(jwt),
          domainId,
          year == null ? LocalDate.now().getYear() : year,
          page,
          size);
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
