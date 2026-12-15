package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.AnnualAttendanceOverview;
import java.util.UUID;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;



import java.io.InputStream;
import java.util.Map;
import java.util.List;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

@org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition(
   info = @org.eclipse.microprofile.openapi.annotations.info.Info(
        title = "", version="1.0.0-dev", description=""
   ),
   tags = @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="", description="")
)
@org.eclipse.microprofile.openapi.annotations.tags.Tag(name="", description="")
@org.eclipse.microprofile.openapi.annotations.security.SecuritySchemes(value = {
    @org.eclipse.microprofile.openapi.annotations.security.SecurityScheme(
        securitySchemeName = "bearerAuth",
        type = org.eclipse.microprofile.openapi.annotations.enums.SecuritySchemeType.HTTP,
        description = "",
        scheme = "bearer", bearerFormat = "JWT"
    )
})
@Path("/api/event/attendance-overview")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", comments = "Generator version: 7.28.0")
public interface EventApi {

    @GET
    @Path("/csv")
    @Produces({ "text/csv" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "annualAttendanceCsv", summary = "Download all visible annual guest attendance as UTF-8 CSV", description = "Uses the same authorization and distinct-event semantics as the paged matrix. Includes all visible people and event columns, not just the current page. Names are CSV-quoted and spreadsheet formula prefixes are neutralized.")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Event")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Downloadable complete visible report", headers = { 
                @org.eclipse.microprofile.openapi.annotations.headers.Header(name = "Content-Disposition", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.STRING), description = "")
            }, content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "text/csv", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = String.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid domain/year",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "text/csv")
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Authentication required",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "text/csv")
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Active account required",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "text/csv")
        })
    })
    Response annualAttendanceCsv(@QueryParam("domainId") @NotNull   UUID domainId
,@QueryParam("year") @Min(1) @Max(9998)   Integer year
);


    @GET
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "annualAttendanceOverview", summary = "Read visible current guest attendance for a domain and calendar year", description = "Events include empty visible events. Rows and distinct-event totals exclude hidden people and non-guest or historical attendance. Persons are ordered by total descending, name ascending and entity ID.")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Event")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Visible events and a bounded page of people with distinct guest totals",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AnnualAttendanceOverview.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid domain/year/page parameters",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json")
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Authentication required",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json")
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Active account required",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json")
        })
    })
    Response annualAttendanceOverview(@QueryParam("domainId") @NotNull   UUID domainId
,@QueryParam("year") @Min(1) @Max(9998)  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Calendar year; defaults to the current year.")  Integer year
,@QueryParam("page") @Min(0) @DefaultValue("0")   Integer page
,@QueryParam("size") @Min(1) @Max(100) @DefaultValue("50")   Integer size
);

}
