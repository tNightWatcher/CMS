package com.xinyuan.cms;

import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.CompanyApiController;
import com.xinyuan.cms.dto.CompanyNameDTO;
import com.xinyuan.cms.dto.SwitchCompanyDTO;
import com.xinyuan.cms.dto.TransferAdminDTO;
import com.xinyuan.cms.service.CompanyService;
import com.xinyuan.cms.vo.CompanyInvitationVO;
import com.xinyuan.cms.vo.CompanyVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公司接口控制器测试。
 */
@ExtendWith(MockitoExtension.class)
class CompanyApiControllerTest {

    @Mock
    private CompanyService companyService;
    @InjectMocks
    private CompanyApiController controller;

    @Test
    void create_shouldReturnCompanyVO() {
        CompanyNameDTO dto = new CompanyNameDTO();
        dto.setName("新公司");
        CompanyVO vo = new CompanyVO();
        vo.setId(10L);
        vo.setName("新公司");
        when(companyService.createCompany("新公司")).thenReturn(vo);

        Result<CompanyVO> result = controller.create(dto);

        assertEquals(0, result.getCode());
        assertEquals(10L, result.getData().getId());
    }

    @Test
    void switchCompany_shouldDelegate() {
        CompanyVO vo = new CompanyVO();
        vo.setId(10L);
        vo.setCurrent(true);
        SwitchCompanyDTO dto = new SwitchCompanyDTO();
        dto.setCompanyId(10L);
        when(companyService.switchCompany(10L)).thenReturn(vo);

        Result<CompanyVO> result = controller.switchCompany(dto);

        assertEquals(true, result.getData().getCurrent());
        verify(companyService).switchCompany(10L);
    }

    @Test
    void transferAdmin_shouldPassTargetUserId() {
        CompanyVO vo = new CompanyVO();
        TransferAdminDTO dto = new TransferAdminDTO();
        dto.setUserId(20L);
        when(companyService.transferAdmin(10L, 20L)).thenReturn(vo);

        controller.transferAdmin(10L, dto);

        verify(companyService).transferAdmin(10L, 20L);
    }

    @Test
    void acceptInvitation_shouldUseLoggedInInvitee() {
        CompanyInvitationVO vo = new CompanyInvitationVO();
        vo.setStatus("ACCEPTED");
        when(companyService.respondInvitation(30L, true)).thenReturn(vo);

        Result<CompanyInvitationVO> result = controller.acceptInvitation(30L);

        assertEquals("ACCEPTED", result.getData().getStatus());
        verify(companyService).respondInvitation(30L, true);
    }

    @Test
    void myCompanies_shouldDelegate() {
        when(companyService.listMyCompanies()).thenReturn(List.of(new CompanyVO()));

        Result<List<CompanyVO>> result = controller.myCompanies();

        assertEquals(1, result.getData().size());
    }
}
